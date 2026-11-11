package com.taskflow.shared.eventbus;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskflow.shared.events.DomainEvent;
import java.nio.charset.StandardCharsets;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Publishes domain events to Kafka following docs/events.md:
 * topic taskflow.task-events, key taskId, headers eventType and schemaVersion.
 * Active only when taskflow.events.transport=kafka.
 */
@Component
@ConditionalOnProperty(name = "taskflow.events.transport", havingValue = "kafka")
public class KafkaEventPublisher implements EventPublisher {

    public static final String TOPIC = "taskflow.task-events";
    private static final String SCHEMA_VERSION = "1";
    private static final Logger log = LoggerFactory.getLogger(KafkaEventPublisher.class);

    private final KafkaTemplate<String, String> kafka;
    private final ObjectMapper mapper;

    public KafkaEventPublisher(KafkaTemplate<String, String> kafka, ObjectMapper mapper) {
        this.kafka = kafka;
        this.mapper = mapper;
    }

    @Override
    public void publish(DomainEvent event) {
        ProducerRecord<String, String> record = toRecord(event);
        if (record == null) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send(record);
                }
            });
        } else {
            send(record);
        }
    }

    private ProducerRecord<String, String> toRecord(DomainEvent event) {
        try {
            JsonNode node = mapper.valueToTree(event);
            String key = node.path("taskId").asText();
            String value = mapper.writeValueAsString(node);
            ProducerRecord<String, String> record = new ProducerRecord<>(TOPIC, key, value);
            record.headers().add("eventType",
                    event.getClass().getSimpleName().getBytes(StandardCharsets.UTF_8));
            record.headers().add("schemaVersion", SCHEMA_VERSION.getBytes(StandardCharsets.UTF_8));
            return record;
        } catch (JsonProcessingException | RuntimeException e) {
            log.error("Could not serialize {}; event not published", event.getClass().getSimpleName(), e);
            return null;
        }
    }

    private void send(ProducerRecord<String, String> record) {
        try {
            sendAsync(record);
        } catch (RuntimeException e) {
            log.error("Failed to publish event with key {} to {}", record.key(), TOPIC, e);
        }
    }

    private void sendAsync(ProducerRecord<String, String> record) {
        kafka.send(record).whenComplete((result, ex) -> {
            if (ex != null) {
                log.error("Failed to publish event with key {} to {}", record.key(), TOPIC, ex);
            }
        });
    }
}
