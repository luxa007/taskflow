package com.taskflow.integration;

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
class TaskLifecycleIntegrationTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    private record Account(long id, String token) {}

    // ----------------------------------------------------------------------- scenarios

    @Test
    void fullLifecycle_withOneRoundOfChanges_notifiesTheRightPeople() throws Exception {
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

        // Employee: assigned, changes requested, approved. Manager: two submissions.
        List<String> employeeMessages = notificationMessages(employee);
        assertThat(employeeMessages).anyMatch(m -> m.contains("assigned") && m.contains("Build Login API"));
        assertThat(employeeMessages).anyMatch(m -> m.contains("Changes requested") && m.contains("Add input validation"));
        assertThat(employeeMessages).anyMatch(m -> m.contains("approved"));

        List<String> managerMessages = notificationMessages(manager);
        assertThat(managerMessages.stream().filter(m -> m.contains("submitted for review")).count()).isEqualTo(2);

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
    void notificationsAreScopedToTheCaller() throws Exception {
        Account manager = register("PROJECT_MANAGER");
        Account employee = register("EMPLOYEE");
        long projectId = createProject(manager);
        addMember(manager, projectId, employee.id());
        long taskId = createTask(manager, projectId);
        call(post("/api/tasks/{t}/assign/{u}", taskId, employee.id()), manager, null, 200);

        JsonNode employeeInbox = call(get("/api/notifications"), employee, null, 200);
        long notificationId = employeeInbox.get(0).get("id").asLong();

        // Another user cannot mark it as read; the owner can.
        call(patch("/api/notifications/{id}/read", notificationId), manager, null, 404);
        call(patch("/api/notifications/{id}/read", notificationId), employee, null, 204);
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

    private List<String> notificationMessages(Account account) throws Exception {
        JsonNode notifications = call(get("/api/notifications"), account, null, 200);
        List<String> messages = new ArrayList<>();
        notifications.forEach(n -> messages.add(n.get("message").asText()));
        return messages;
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
