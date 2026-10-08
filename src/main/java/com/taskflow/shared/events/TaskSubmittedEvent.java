package com.taskflow.shared.events;

import java.time.Instant;
import java.util.UUID;

/** An employee submitted a task for review. Recipient: the project manager. */
public record TaskSubmittedEvent(
        UUID eventId,
        Instant occurredAt,
        Long taskId,
        String taskTitle,
        Long recipientUserId,
        Long actorUserId
) implements DomainEvent {

    public static TaskSubmittedEvent of(Long taskId, String taskTitle, Long recipientUserId, Long actorUserId) {
        return new TaskSubmittedEvent(UUID.randomUUID(), Instant.now(), taskId, taskTitle, recipientUserId, actorUserId);
    }
}
