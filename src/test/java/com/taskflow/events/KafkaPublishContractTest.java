package com.taskflow.events;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.taskflow.shared.eventbus.KafkaEventPublisher;
import com.taskflow.shared.events.DomainEvent;
import com.taskflow.shared.events.TaskAssignedEvent;
import com.taskflow.shared.events.TaskChangesRequestedEvent;
import com.taskflow.shared.events.TaskCompletedEvent;
import com.taskflow.shared.events.TaskSubmittedEvent;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Publishes each sample event through the real KafkaEventPublisher into a real Kafka and checks
 * topic, key, headers and JSON against docs/events/samples. Skipped when Docker is not running.
 */
@Testcontainers(disabledWithoutDocker = true)
class KafkaPublishContractTest {

    @Container
    static final KafkaContainer KAFKA = new KafkaContainer(DockerImageName.parse("apache/kafka:3.8.0"));

    // Same Jackson setup Spring Boot uses (java.time module, ISO-8601 dates).
    private static final ObjectMapper MAPPER = Jackson2ObjectMapperBuilder.json()
            .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS).build();

    private static final Map<String, Class<? extends DomainEvent>> EVENTS = Map.of(
            "TaskAssignedEvent", TaskAssignedEvent.class,
            "TaskSubmittedEvent", TaskSubmittedEvent.class,
            "TaskChangesRequestedEvent", TaskChangesRequestedEvent.class,
            "TaskCompletedEvent", TaskCompletedEvent.class);

    @Test
    void publishedRecordsMatchTheSamples() throws Exception {
        Map<String, Object> producerProps = new HashMap<>();
        producerProps.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers());
        producerProps.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        producerProps.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        KafkaTemplate<String, String> template =
                new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(producerProps));
        KafkaEventPublisher publisher = new KafkaEventPublisher(template, MAPPER);

        for (Map.Entry<String, Class<? extends DomainEvent>> e : EVENTS.entrySet()) {
            publisher.publish(MAPPER.treeToValue(sample(e.getKey()), e.getValue()));
        }
        template.flush();

        Map<String, ConsumerRecord<String, String>> received = consume(EVENTS.size());
        assertThat(received.keySet()).containsExactlyInAnyOrderElementsOf(EVENTS.keySet());

        for (String type : EVENTS.keySet()) {
            ConsumerRecord<String, String> record = received.get(type);
            JsonNode sample = sample(type);
            assertThat(record.topic()).isEqualTo("taskflow.task-events");
            assertThat(record.key()).as("key of " + type).isEqualTo(sample.get("taskId").asText());
            assertThat(header(record, "schemaVersion")).as("schemaVersion of " + type).isEqualTo("1");
            assertThat(MAPPER.readTree(record.value())).as("value of " + type).isEqualTo(sample);
        }
    }

    private static JsonNode sample(String eventType) throws Exception {
        return MAPPER.readTree(Path.of("docs", "events", "samples", eventType + ".json").toFile());
    }

    private static String header(ConsumerRecord<String, String> record, String name) {
        return new String(record.headers().lastHeader(name).value(), StandardCharsets.UTF_8);
    }

    private static Map<String, ConsumerRecord<String, String>> consume(int expected) {
        Map<String, Object> props = new HashMap<>();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers());
        props.put(ConsumerConfig.GROUP_ID_CONFIG, "contract-test");
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);

        Map<String, ConsumerRecord<String, String>> byType = new HashMap<>();
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(props)) {
            consumer.subscribe(List.of("taskflow.task-events"));
            long deadline = System.currentTimeMillis() + 30_000;
            while (byType.size() < expected && System.currentTimeMillis() < deadline) {
                for (ConsumerRecord<String, String> r : consumer.poll(Duration.ofMillis(500))) {
                    byType.put(header(r, "eventType"), r);
                }
            }
        }
        return byType;
    }
}
