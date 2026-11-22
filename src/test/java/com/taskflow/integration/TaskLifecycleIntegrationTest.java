package com.taskflow.integration;

import com.taskflow.shared.events.TaskAssignedEvent;
import com.taskflow.shared.events.TaskChangesRequestedEvent;
import com.taskflow.shared.events.TaskCompletedEvent;
import com.taskflow.shared.events.TaskSubmittedEvent;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end tests through the real Spring context (security filter chain, database, event bus).
 * They prove that user -> workspace -> notification cooperate, and that the membership,
 * permission and lifecycle rules are enforced. Every test creates its own users, so tests do not
 * depend on each other.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@RecordApplicationEvents
class TaskLifecycleIntegrationTest {

    @Autowired private ApplicationEvents applicationEvents;

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    private record Account(long id, String token) {}

    // ----------------------------------------------------------------------- scenarios

    @Test
    void fullLifecycle_withOneRoundOfChanges_publishesTheRightEvents() throws Exception {
        Account manager = register("PROJECT_MANAGER");
        Account employee = register("EMPLOYEE");
        long projectId = createProject(manager);
        addMember(manager, projectId, employee.id());
        long taskId = createTask(manager, projectId);

        assertThat(call(post("/api/tasks/{t}/assign/{u}", taskId, employee.id()), manager, null, 200)
                .get("assignedUserId").asLong()).isEqualTo(employee.id());

        assertThat(statusOf(call(post("/api/tasks/{t}/start", taskId), employee, null, 200))).isEqualTo("IN_PROGRESS");
        assertThat(statusOf(call(post("/api/tasks/{t}/submit", taskId), employee, Map.of("note", "first attempt"), 200)))
                .isEqualTo("SUBMITTED");

        assertThat(statusOf(call(post("/api/tasks/{t}/request-changes", taskId), manager,
                Map.of("comment", "Add input validation"), 200))).isEqualTo("IN_PROGRESS");

        call(post("/api/tasks/{t}/submit", taskId), employee, Map.of("note", "validation added"), 200);
        assertThat(statusOf(call(post("/api/tasks/{t}/approve", taskId), manager, null, 200))).isEqualTo("DONE");

        // Core publishes one event per step; turning them into notifications is the Notification service's job.
        assertThat(applicationEvents.stream(TaskAssignedEvent.class)).hasSize(1);
        assertThat(applicationEvents.stream(TaskSubmittedEvent.class)).hasSize(2);
        assertThat(applicationEvents.stream(TaskChangesRequestedEvent.class)).hasSize(1);
        assertThat(applicationEvents.stream(TaskCompletedEvent.class)).hasSize(1);

        // Review history keeps both rounds, newest first.
        JsonNode submissions = call(get("/api/tasks/{t}/submissions", taskId), manager, null, 200);
        assertThat(submissions.size()).isEqualTo(2);
        assertThat(submissions.get(0).get("decision").asText()).isEqualTo("APPROVED");
        assertThat(submissions.get(1).get("decision").asText()).isEqualTo("CHANGES_REQUESTED");
        assertThat(submissions.get(1).get("reviewComment").asText()).isEqualTo("Add input validation");
    }

    @Test
    void projectCreator_isManagerAndFirstMember() throws Exception {
        Account manager = register("PROJECT_MANAGER");
        JsonNode project = call(post("/api/projects"), manager,
                Map.of("name", "Proj " + UUID.randomUUID()), 201);

        assertThat(project.get("managerId").asLong()).isEqualTo(manager.id());
        assertThat(project.get("memberIds").toString()).contains(String.valueOf(manager.id()));
    }

    @Test
    void cannotAssignTaskToSomeoneWhoIsNotAProjectMember() throws Exception {
        Account manager = register("PROJECT_MANAGER");
        Account outsider = register("EMPLOYEE");
        long taskId = createTask(manager, createProject(manager));

        call(post("/api/tasks/{t}/assign/{u}", taskId, outsider.id()), manager, null, 400);
    }

    @Test
    void onlyTheProjectManagerCanAssign() throws Exception {
        Account manager = register("PROJECT_MANAGER");
        Account otherManager = register("PROJECT_MANAGER");
        Account employee = register("EMPLOYEE");
        long projectId = createProject(manager);
        addMember(manager, projectId, employee.id());
        long taskId = createTask(manager, projectId);

        call(post("/api/tasks/{t}/assign/{u}", taskId, employee.id()), otherManager, null, 403);
    }

    @Test
    void employeeCannotCreateProjectOrApprove() throws Exception {
        Account manager = register("PROJECT_MANAGER");
        Account employee = register("EMPLOYEE");
        long projectId = createProject(manager);
        addMember(manager, projectId, employee.id());
        long taskId = createTask(manager, projectId);
        call(post("/api/tasks/{t}/assign/{u}", taskId, employee.id()), manager, null, 200);
        call(post("/api/tasks/{t}/submit", taskId), employee, null, 200);

        call(post("/api/projects"), employee, Map.of("name", "Nope"), 403);
        call(post("/api/tasks/{t}/approve", taskId), employee, null, 403);
    }

    @Test
    void onlyTheAssigneeCanSubmit() throws Exception {
        Account manager = register("PROJECT_MANAGER");
        Account assignee = register("EMPLOYEE");
        Account teammate = register("EMPLOYEE");
        long projectId = createProject(manager);
        addMember(manager, projectId, assignee.id());
        addMember(manager, projectId, teammate.id());
        long taskId = createTask(manager, projectId);
        call(post("/api/tasks/{t}/assign/{u}", taskId, assignee.id()), manager, null, 200);

        call(post("/api/tasks/{t}/submit", taskId), teammate, null, 403);
    }

    @Test
    void invalidTransitionsAreRejectedWithConflict() throws Exception {
        Account manager = register("PROJECT_MANAGER");
        Account employee = register("EMPLOYEE");
        long projectId = createProject(manager);
        addMember(manager, projectId, employee.id());
        long taskId = createTask(manager, projectId);
        call(post("/api/tasks/{t}/assign/{u}", taskId, employee.id()), manager, null, 200);

        call(post("/api/tasks/{t}/approve", taskId), manager, null, 409);   // not submitted yet
        call(post("/api/tasks/{t}/start", taskId), employee, null, 200);
        call(post("/api/tasks/{t}/start", taskId), employee, null, 409);    // already started
    }

    @Test
    void requestingChangesNeedsAComment() throws Exception {
        Account manager = register("PROJECT_MANAGER");
        Account employee = register("EMPLOYEE");
        long projectId = createProject(manager);
        addMember(manager, projectId, employee.id());
        long taskId = createTask(manager, projectId);
        call(post("/api/tasks/{t}/assign/{u}", taskId, employee.id()), manager, null, 200);
        call(post("/api/tasks/{t}/submit", taskId), employee, null, 200);

        call(post("/api/tasks/{t}/request-changes", taskId), manager, Map.of("comment", "  "), 400);
    }

    @Test
    void cannotRemoveAMemberWhoStillHasOpenTasks() throws Exception {
        Account manager = register("PROJECT_MANAGER");
        Account employee = register("EMPLOYEE");
        long projectId = createProject(manager);
        addMember(manager, projectId, employee.id());
        long taskId = createTask(manager, projectId);
        call(post("/api/tasks/{t}/assign/{u}", taskId, employee.id()), manager, null, 200);

        call(delete("/api/projects/{p}/members/{u}", projectId, employee.id()), manager, null, 409);
    }

    @Test
    void nonMembersCannotReadProjectTasksAndUnauthenticatedCallsGet401() throws Exception {
        Account manager = register("PROJECT_MANAGER");
        Account outsider = register("EMPLOYEE");
        long projectId = createProject(manager);

        call(get("/api/tasks").param("projectId", String.valueOf(projectId)), outsider, null, 403);
        mvc.perform(get("/api/projects")).andExpect(status().isUnauthorized());
    }
    @Test
    void submissionsAreOnlyVisibleToProjectMembers() throws Exception {
        Account manager = register("PROJECT_MANAGER");
        Account employee = register("EMPLOYEE");
        Account outsider = register("EMPLOYEE");
        long projectId = createProject(manager);
        addMember(manager, projectId, employee.id());
        long taskId = createTask(manager, projectId);
        call(post("/api/tasks/{t}/assign/{u}", taskId, employee.id()), manager, null, 200);
        call(post("/api/tasks/{t}/submit", taskId), employee, Map.of("note", "done"), 200);

        assertThat(call(get("/api/tasks/{t}/submissions", taskId), employee, null, 200).size()).isEqualTo(1);
        call(get("/api/tasks/{t}/submissions", taskId), outsider, null, 403);
        mvc.perform(get("/api/tasks/{t}/submissions", taskId)).andExpect(status().isUnauthorized());
    }

    @Test
    void employeeCannotCreateTasksOrManageMembers() throws Exception {
        Account manager = register("PROJECT_MANAGER");
        Account employee = register("EMPLOYEE");
        Account candidate = register("EMPLOYEE");
        long projectId = createProject(manager);
        addMember(manager, projectId, employee.id());

        call(post("/api/tasks"), employee,
                Map.of("projectId", projectId, "title", "Sneaky", "priority", "LOW"), 403);
        call(post("/api/projects/{p}/members/{u}", projectId, candidate.id()), employee, null, 403);
        call(delete("/api/projects/{p}/members/{u}", projectId, employee.id()), employee, null, 403);
    }

    @Test
    void onlyTheAssigneeCanStart() throws Exception {
        Account manager = register("PROJECT_MANAGER");
        Account assignee = register("EMPLOYEE");
        Account teammate = register("EMPLOYEE");
        long projectId = createProject(manager);
        addMember(manager, projectId, assignee.id());
        addMember(manager, projectId, teammate.id());
        long taskId = createTask(manager, projectId);
        call(post("/api/tasks/{t}/assign/{u}", taskId, assignee.id()), manager, null, 200);

        call(post("/api/tasks/{t}/start", taskId), teammate, null, 403);
    }

    @Test
    void canRemoveAMemberWhoHasNoOpenTasks() throws Exception {
        Account manager = register("PROJECT_MANAGER");
        Account employee = register("EMPLOYEE");
        long projectId = createProject(manager);
        addMember(manager, projectId, employee.id());

        mvc.perform(delete("/api/projects/{p}/members/{u}", projectId, employee.id())
                        .header("Authorization", "Bearer " + manager.token()))
                .andExpect(status().is2xxSuccessful());

        JsonNode project = call(get("/api/projects/{p}", projectId), manager, null, 200);
        List<Long> ids = new ArrayList<>();
        project.get("memberIds").forEach(n -> ids.add(n.asLong()));
        assertThat(ids).doesNotContain(employee.id());
    }


    // ------------------------------------------------------------------------ helpers

    /**
     * Public registration only ever creates an EMPLOYEE. Managers and admins are created by the
     * bootstrap admin through POST /api/users, exactly as in production.
     */
    private Account register(String role) throws Exception {
        String email = role.toLowerCase() + "-" + UUID.randomUUID() + "@taskflow.dev";
        if ("EMPLOYEE".equals(role)) {
            JsonNode response = call(post("/api/auth/register"), null,
                    Map.of("email", email, "password", "pass1234", "fullName", role + " Test"), 201);
            return new Account(response.get("userId").asLong(), response.get("token").asText());
        }
        JsonNode adminLogin = call(post("/api/auth/login"), null,
                Map.of("email", "admin@taskflow.dev", "password", "ChangeMe123!"), 200);
        Account admin = new Account(adminLogin.get("userId").asLong(), adminLogin.get("token").asText());
        JsonNode created = call(post("/api/users"), admin,
                Map.of("email", email, "password", "pass1234", "fullName", role + " Test", "role", role), 201);
        JsonNode login = call(post("/api/auth/login"), null, Map.of("email", email, "password", "pass1234"), 200);
        return new Account(created.get("id").asLong(), login.get("token").asText());
    }

    private long createProject(Account manager) throws Exception {
        JsonNode project = call(post("/api/projects"), manager,
                Map.of("name", "Project " + UUID.randomUUID(), "description", "demo"), 201);
        return project.get("id").asLong();
    }

    private void addMember(Account manager, long projectId, long userId) throws Exception {
        call(post("/api/projects/{p}/members/{u}", projectId, userId), manager, null, 200);
    }

    private long createTask(Account manager, long projectId) throws Exception {
        JsonNode task = call(post("/api/tasks"), manager,
                Map.of("projectId", projectId, "title", "Build Login API", "priority", "HIGH"), 201);
        return task.get("id").asLong();
    }

    private static String statusOf(JsonNode task) {
        return task.get("status").asText();
    }

    /** Performs a request as the given account, asserts the HTTP status and returns the JSON body. */
    private JsonNode call(MockHttpServletRequestBuilder request, Account as, Object body, int expectedStatus)
            throws Exception {
        if (as != null) {
            request.header("Authorization", "Bearer " + as.token());
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        }
        String response = mvc.perform(request)
                .andExpect(status().is(expectedStatus))
                .andReturn().getResponse().getContentAsString();
        return response.isBlank() ? null : json.readTree(response);
    }
}
