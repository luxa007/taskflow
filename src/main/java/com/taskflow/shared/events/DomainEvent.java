package com.taskflow.shared.events;

import java.time.Instant;
import java.util.UUID;

/**
 * Contract for every cross-module event.
 *
 * Events are self-contained: they carry everything the consumer needs, so the
 * Notification side never calls back into Core. eventId lets a consumer detect
 * duplicate delivery (Kafka is at-least-once).
 */
public interface DomainEvent {
    UUID eventId();

    Instant occurredAt();
}
