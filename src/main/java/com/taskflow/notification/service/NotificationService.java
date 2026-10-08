package com.taskflow.notification.service;

import com.taskflow.notification.domain.Notification;
import com.taskflow.notification.repository.NotificationRepository;
import com.taskflow.shared.errors.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    // Own transaction: it is called after the publisher's transaction has already committed.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Notification create(Long recipientUserId, String message) {
        return notificationRepository.save(new Notification(recipientUserId, message));
    }

    @Transactional(readOnly = true)
    public List<Notification> listForUser(Long userId) {
        return notificationRepository.findByRecipientUserIdOrderByCreatedAtDesc(userId);
    }

    /** A user can only mark their own notifications; anyone else's look like they do not exist. */
    @Transactional
    public void markRead(Long notificationId, Long userId) {
        Notification notification = notificationRepository.findById(notificationId)
                .filter(n -> n.getRecipientUserId().equals(userId))
                .orElseThrow(() -> new NotFoundException("Notification not found: " + notificationId));
        notification.setRead(true);
        notificationRepository.save(notification);
    }
}
