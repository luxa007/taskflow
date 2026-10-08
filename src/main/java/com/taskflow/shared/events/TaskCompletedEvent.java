package com.taskflow.shared.events;

import java.time.Instant;
import java.util.UUID;

/** A manager approved a submitted task (it is now DONE). Recipient: the assignee. */
public record TaskCompletedEvent(
        UUID eventId,
        Instant occurredAt,
        Long taskId,
        String taskTitle,
        Long recipientUserId,
        Long actorUserId
) implements DomainEvent {

    public static TaskCompletedEvent of(Long taskId, String taskTitle, Long recipientUserId, Long actorUserId) {
        return new TaskCompletedEvent(UUID.randomUUID(), Instant.now(), taskId, taskTitle, recipientUserId, actorUserId);
    }
}
