package com.taskflow.events;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.taskflow.shared.events.TaskAssignedEvent;
import com.taskflow.shared.events.TaskChangesRequestedEvent;
import com.taskflow.shared.events.TaskCompletedEvent;
import com.taskflow.shared.events.TaskSubmittedEvent;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Keeps the Kafka event contract honest. The sample files in docs/events/samples are the contract
 * shared with the Notification service. Each test checks both directions:
 *  - what Core would send serializes to exactly the sample, and
 *  - the sample parses back into the same event.
 * The Notification service runs the mirror-image test against its own copy of the same files, so
 * if either side drifts, that side's build fails: no meeting needed.
 */
class EventContractTest {

    private static final ObjectMapper MAPPER = JsonMapper.builder()
            .addModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .build();

    @Test
    void taskAssignedEventMatchesItsSample() throws Exception {
        check(new TaskAssignedEvent(
                        UUID.fromString("3f2a9c1e-5b7d-4e8a-9c21-7d4e5f6a8b90"),
                        Instant.parse("2026-10-14T09:30:00Z"), 12L, "Build Login API", 2L, 1L),
                "TaskAssignedEvent.json", TaskAssignedEvent.class);
    }

    @Test
    void taskSubmittedEventMatchesItsSample() throws Exception {
        check(new TaskSubmittedEvent(
                        UUID.fromString("8b1d4f20-6c3e-4a97-b5d2-1e9f0a7c3d46"),
                        Instant.parse("2026-10-14T11:05:00Z"), 12L, "Build Login API", 1L, 2L),
                "TaskSubmittedEvent.json", TaskSubmittedEvent.class);
    }

    @Test
    void taskChangesRequestedEventMatchesItsSample() throws Exception {
        check(new TaskChangesRequestedEvent(
                        UUID.fromString("c4e7a913-2d58-4b06-8f1a-5a3c9d7e2b14"),
                        Instant.parse("2026-10-14T13:40:00Z"), 12L, "Build Login API", 2L, 1L,
                        "Add input validation"),
                "TaskChangesRequestedEvent.json", TaskChangesRequestedEvent.class);
    }

    @Test
    void taskCompletedEventMatchesItsSample() throws Exception {
        check(new TaskCompletedEvent(
                        UUID.fromString("5d9b2e68-1f47-4c83-a0e6-9b8d3c5f7a21"),
                        Instant.parse("2026-10-14T16:15:00Z"), 12L, "Build Login API", 2L, 1L),
                "TaskCompletedEvent.json", TaskCompletedEvent.class);
    }

    private static <T> void check(T event, String sampleFile, Class<T> type) throws Exception {
        JsonNode sample = MAPPER.readTree(Path.of("docs", "events", "samples", sampleFile).toFile());

        // Serialize and re-parse, so numbers are compared the way a real consumer would read them.
        JsonNode sent = MAPPER.readTree(MAPPER.writeValueAsString(event));

        assertThat(sent).as("what Core sends must equal the sample " + sampleFile).isEqualTo(sample);
        assertThat(MAPPER.treeToValue(sample, type)).as("the sample must parse back into the event").isEqualTo(event);
    }
}
