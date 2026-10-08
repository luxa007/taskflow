package com.taskflow.notification.listener;

import com.taskflow.notification.service.NotificationService;
import com.taskflow.shared.events.TaskAssignedEvent;
import com.taskflow.shared.events.TaskChangesRequestedEvent;
import com.taskflow.shared.events.TaskCompletedEvent;
import com.taskflow.shared.events.TaskSubmittedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Turns task events into notifications.
 *
 * Self-contained: it uses only what the event carries and never calls the workspace or user
 * modules, exactly as the separate Notification Service will have to once Kafka sits in between.
 *
 * It runs AFTER the publishing transaction commits, and failures are logged instead of
 * propagated, so a notification problem can never roll back or fail a task operation.
 * When this module is extracted, this class is replaced by a Kafka consumer calling the same
 * NotificationService methods.
 */
@Component
public class DomainEventListener {

    private static final Logger log = LoggerFactory.getLogger(DomainEventListener.class);

    private final NotificationService notificationService;

    public DomainEventListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onTaskAssigned(TaskAssignedEvent event) {
        store(event.recipientUserId(), "You have been assigned \"%s\"".formatted(event.taskTitle()));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onTaskSubmitted(TaskSubmittedEvent event) {
        store(event.recipientUserId(), "\"%s\" was submitted for review".formatted(event.taskTitle()));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onTaskChangesRequested(TaskChangesRequestedEvent event) {
        store(event.recipientUserId(),
                "Changes requested on \"%s\": %s".formatted(event.taskTitle(), event.reviewComment()));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onTaskCompleted(TaskCompletedEvent event) {
        store(event.recipientUserId(), "\"%s\" was approved and is now done".formatted(event.taskTitle()));
    }

    private void store(Long recipientUserId, String message) {
        try {
            notificationService.create(recipientUserId, message);
        } catch (RuntimeException ex) {
            log.error("Could not store notification for user {}", recipientUserId, ex);
        }
    }
}
