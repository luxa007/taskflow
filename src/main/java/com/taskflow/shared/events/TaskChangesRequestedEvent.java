package com.taskflow.shared.events;

import java.time.Instant;
import java.util.UUID;

/** A manager sent a submitted task back with a comment. Recipient: the assignee. */
public record TaskChangesRequestedEvent(
        UUID eventId,
        Instant occurredAt,
        Long taskId,
        String taskTitle,
        Long recipientUserId,
        Long actorUserId,
        String reviewComment
) implements DomainEvent {

    public static TaskChangesRequestedEvent of(Long taskId, String taskTitle, Long recipientUserId,
                                               Long actorUserId, String reviewComment) {
        return new TaskChangesRequestedEvent(UUID.randomUUID(), Instant.now(), taskId, taskTitle,
                recipientUserId, actorUserId, reviewComment);
    }
}
