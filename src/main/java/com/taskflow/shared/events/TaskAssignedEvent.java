package com.taskflow.shared.events;

import java.time.Instant;
import java.util.UUID;

/** A manager assigned a task. Recipient: the assignee. */
public record TaskAssignedEvent(
        UUID eventId,
        Instant occurredAt,
        Long taskId,
        String taskTitle,
        Long recipientUserId,
        Long actorUserId
) implements DomainEvent {

    public static TaskAssignedEvent of(Long taskId, String taskTitle, Long recipientUserId, Long actorUserId) {
        return new TaskAssignedEvent(UUID.randomUUID(), Instant.now(), taskId, taskTitle, recipientUserId, actorUserId);
    }
}
