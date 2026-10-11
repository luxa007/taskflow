package com.taskflow.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Drives the real task lifecycle with taskflow.events.transport=kafka and checks which events
 * reach taskflow.task-events: type, key, recipient and actor. Skipped when Docker is not running.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Testcontainers(disabledWithoutDocker = true)
class KafkaLifecycleIntegrationTest {

    @Container
    static final KafkaContainer KAFKA = new KafkaContainer(DockerImageName.parse("apache/kafka:3.8.0"));

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("taskflow.events.transport", () -> "kafka");
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
        // Own in-memory database, so this context does not share state with the other integration tests.
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:taskflow-kafka-lifecycle");
    }

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    private record Account(long id, String token) {}

    @Test
    void eachLifecycleStepPublishesTheRightEvent() throws Exception {
        Account admin = login("admin@taskflow.dev", "ChangeMe123!");

        String managerEmail = "manager-" + UUID.randomUUID() + "@taskflow.dev";
        send(post("/api/users"), admin.token(),
                Map.of("email", managerEmail, "password", "pass1234", "fullName", "Manager", "role", "PROJECT_MANAGER"));
        Account manager = login(managerEmail, "pass1234");

        String employeeEmail = "employee-" + UUID.randomUUID() + "@taskflow.dev";
        JsonNode registered = send(post("/api/auth/register"), null,
                Map.of("email", employeeEmail, "password", "pass1234", "fullName", "Employee"));
        Account employee = new Account(registered.get("userId").asLong(), registered.get("token").asText());

        long projectId = send(post("/api/projects"), manager.token(),
                Map.of("name", "Kafka lifecycle", "description", "demo")).get("id").asLong();
        send(post("/api/projects/{p}/members/{u}", projectId, employee.id()), manager.token(), null);
        long taskId = send(post("/api/tasks"), manager.token(),
                Map.of("projectId", projectId, "title", "Build Login API", "priority", "HIGH")).get("id").asLong();

        send(post("/api/tasks/{t}/assign/{u}", taskId, employee.id()), manager.token(), null);
        send(post("/api/tasks/{t}/start", taskId), employee.token(), null);
        send(post("/api/tasks/{t}/submit", taskId), employee.token(), Map.of("note", "first attempt"));
        send(post("/api/tasks/{t}/request-changes", taskId), manager.token(), Map.of("comment", "Add input validation"));
        send(post("/api/tasks/{t}/submit", taskId), employee.token(), Map.of("note", "validation added"));
        send(post("/api/tasks/{t}/approve", taskId), manager.token(), null);

        List<ConsumerRecord<String, String>> records = consume(5);

        assertThat(records).extracting(r -> header(r, "eventType")).containsExactly(
                "TaskAssignedEvent", "TaskSubmittedEvent", "TaskChangesRequestedEvent",
                "TaskSubmittedEvent", "TaskCompletedEvent");

        long[] recipients = {employee.id(), manager.id(), employee.id(), manager.id(), employee.id()};
        long[] actors = {manager.id(), employee.id(), manager.id(), employee.id(), manager.id()};
        for (int i = 0; i < records.size(); i++) {
            ConsumerRecord<String, String> r = records.get(i);
            JsonNode body = json.readTree(r.value());
            assertThat(r.topic()).isEqualTo("taskflow.task-events");
            assertThat(r.key()).as("key of event " + i).isEqualTo(String.valueOf(taskId));
            assertThat(header(r, "schemaVersion")).isEqualTo("1");
            assertThat(body.get("taskId").asLong()).isEqualTo(taskId);
            assertThat(body.get("recipientUserId").asLong()).as("recipient of event " + i).isEqualTo(recipients[i]);
            assertThat(body.get("actorUserId").asLong()).as("actor of event " + i).isEqualTo(actors[i]);
            assertThat(UUID.fromString(body.get("eventId").asText())).isNotNull();
            assertThat(body.get("occurredAt").isTextual()).as("occurredAt is an ISO string").isTrue();
        }
        assertThat(json.readTree(records.get(2).value()).get("reviewComment").asText())
                .isEqualTo("Add input validation");
    }

    private Account login(String email, String password) throws Exception {
        JsonNode r = send(post("/api/auth/login"), null, Map.of("email", email, "password", password));
        return new Account(r.get("userId").asLong(), r.get("token").asText());
    }

    private JsonNode send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
                          String token, Object body) throws Exception {
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        }
        String response = mvc.perform(request).andExpect(status().is2xxSuccessful())
                .andReturn().getResponse().getContentAsString();
        return response.isBlank() ? json.createObjectNode() : json.readTree(response);
    }

    private static String header(ConsumerRecord<String, String> record, String name) {
        return new String(record.headers().lastHeader(name).value(), StandardCharsets.UTF_8);
    }

    private static List<ConsumerRecord<String, String>> consume(int expected) {
        Map<String, Object> props = new HashMap<>();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers());
        props.put(ConsumerConfig.GROUP_ID_CONFIG, "lifecycle-test-" + UUID.randomUUID());
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);

        List<ConsumerRecord<String, String>> records = new ArrayList<>();
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(props)) {
            consumer.subscribe(List.of("taskflow.task-events"));
            long deadline = System.currentTimeMillis() + 30_000;
            while (records.size() < expected && System.currentTimeMillis() < deadline) {
                consumer.poll(Duration.ofMillis(500)).forEach(records::add);
            }
        }
        return records;
    }
}
