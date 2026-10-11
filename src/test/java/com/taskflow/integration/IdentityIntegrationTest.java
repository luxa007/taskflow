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

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Identity rules through the real Spring context: registration, login, roles, lookups. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class IdentityIntegrationTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    private record Account(long id, String token) {}

    @Test
    void registrationAlwaysCreatesAnEmployee_evenWhenAdminIsRequested() throws Exception {
        String email = uniqueEmail("sneaky");
        JsonNode response = call(post("/api/auth/register"), null,
                Map.of("email", email, "password", "pass1234", "fullName", "Sneaky", "role", "ADMIN"), 201);

        assertThat(response.get("role").asText()).isEqualTo("EMPLOYEE");

        // And the account really has no admin powers.
        call(get("/api/users"), new Account(response.get("userId").asLong(), response.get("token").asText()), null, 403);
    }

    @Test
    void adminCanCreateAManagerAndListUsers() throws Exception {
        Account admin = adminAccount();
        String email = uniqueEmail("manager");

        JsonNode created = call(post("/api/users"), admin,
                Map.of("email", email, "password", "pass1234", "fullName", "New Manager", "role", "PROJECT_MANAGER"), 201);
        assertThat(created.get("role").asText()).isEqualTo("PROJECT_MANAGER");
        assertThat(created.has("passwordHash")).isFalse();

        JsonNode users = call(get("/api/users"), admin, null, 200);
        boolean listed = false;
        for (JsonNode u : users) {
            listed |= email.equals(u.get("email").asText());
        }
        assertThat(listed).isTrue();
    }

    @Test
    void nonAdminsCannotManageUsers() throws Exception {
        Account employee = registerEmployee();
        Account target = registerEmployee();

        call(get("/api/users"), employee, null, 403);
        call(post("/api/users"), employee,
                Map.of("email", uniqueEmail("x"), "password", "pass1234", "fullName", "X", "role", "ADMIN"), 403);
        call(patch("/api/users/{id}/role", target.id()), employee, Map.of("role", "ADMIN"), 403);
    }

    @Test
    void adminCanChangeAnotherUsersRoleButNotTheirOwn() throws Exception {
        Account admin = adminAccount();
        Account employee = registerEmployee();

        JsonNode updated = call(patch("/api/users/{id}/role", employee.id()), admin,
                Map.of("role", "PROJECT_MANAGER"), 200);
        assertThat(updated.get("role").asText()).isEqualTo("PROJECT_MANAGER");

        call(patch("/api/users/{id}/role", admin.id()), admin, Map.of("role", "EMPLOYEE"), 409);
    }

    @Test
    void loginFailsWithTheSameGenericMessageForWrongPasswordAndUnknownEmail() throws Exception {
        Account employee = registerEmployee();
        String knownEmail = call(get("/api/users/me"), employee, null, 200).get("email").asText();

        JsonNode wrongPassword = call(post("/api/auth/login"), null,
                Map.of("email", knownEmail, "password", "not-the-password"), 401);
        JsonNode unknownEmail = call(post("/api/auth/login"), null,
                Map.of("email", uniqueEmail("ghost"), "password", "pass1234"), 401);

        assertThat(wrongPassword.get("error").asText()).isEqualTo(unknownEmail.get("error").asText());
    }

    @Test
    void duplicateEmailIsRejectedCaseInsensitively() throws Exception {
        String email = uniqueEmail("dup");
        call(post("/api/auth/register"), null,
                Map.of("email", email, "password", "pass1234", "fullName", "First"), 201);

        call(post("/api/auth/register"), null,
                Map.of("email", email.toUpperCase(), "password", "pass1234", "fullName", "Second"), 409);
    }

    @Test
    void shortPasswordIsRejectedWithAFieldError() throws Exception {
        JsonNode error = call(post("/api/auth/register"), null,
                Map.of("email", uniqueEmail("weak"), "password", "short", "fullName", "Weak"), 400);

        assertThat(error.get("fields").has("password")).isTrue();
    }

    @Test
    void meReturnsTheCaller() throws Exception {
        Account employee = registerEmployee();

        JsonNode me = call(get("/api/users/me"), employee, null, 200);

        assertThat(me.get("id").asLong()).isEqualTo(employee.id());
        assertThat(me.get("role").asText()).isEqualTo("EMPLOYEE");
    }

    @Test
    void managersCanSearchUsersButEmployeesCannot() throws Exception {
        String needle = UUID.randomUUID().toString();
        Account target = registerEmployeeWithEmail("findme-" + needle + "@taskflow.dev");
        Account employee = registerEmployee();
        Account manager = managerAccount();

        JsonNode found = call(get("/api/users/search").param("q", needle), manager, null, 200);
        assertThat(found.size()).isEqualTo(1);
        assertThat(found.get(0).get("id").asLong()).isEqualTo(target.id());

        call(get("/api/users/search").param("q", needle), employee, null, 403);
        call(get("/api/users/search").param("q", "a"), manager, null, 400);
    }

    @Test
    void anySignedInUserCanFetchDisplayNamesButNeverEmails() throws Exception {
        Account first = registerEmployee();
        Account second = registerEmployee();

        JsonNode names = call(get("/api/users/names").param("ids", first.id() + "," + second.id()), first, null, 200);

        assertThat(names.size()).isEqualTo(2);
        assertThat(names.get(0).has("fullName")).isTrue();
        assertThat(names.get(0).has("email")).isFalse();
    }

    @Test
    void userEndpointsNeedAToken() throws Exception {
        mvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());
    }

    // ------------------------------------------------------------------------ helpers

    private static String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@taskflow.dev";
    }

    private Account registerEmployee() throws Exception {
        return registerEmployeeWithEmail(uniqueEmail("employee"));
    }

    private Account registerEmployeeWithEmail(String email) throws Exception {
        JsonNode r = call(post("/api/auth/register"), null,
                Map.of("email", email, "password", "pass1234", "fullName", "Employee Test"), 201);
        return new Account(r.get("userId").asLong(), r.get("token").asText());
    }

    private Account adminAccount() throws Exception {
        JsonNode login = call(post("/api/auth/login"), null,
                Map.of("email", "admin@taskflow.dev", "password", "ChangeMe123!"), 200);
        return new Account(login.get("userId").asLong(), login.get("token").asText());
    }

    private Account managerAccount() throws Exception {
        String email = uniqueEmail("manager");
        JsonNode created = call(post("/api/users"), adminAccount(),
                Map.of("email", email, "password", "pass1234", "fullName", "Manager Test", "role", "PROJECT_MANAGER"), 201);
        JsonNode login = call(post("/api/auth/login"), null, Map.of("email", email, "password", "pass1234"), 200);
        return new Account(created.get("id").asLong(), login.get("token").asText());
    }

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
