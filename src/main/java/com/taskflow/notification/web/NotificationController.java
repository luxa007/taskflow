package com.taskflow.notification.web;

import com.taskflow.notification.domain.Notification;
import com.taskflow.notification.service.NotificationService;
import com.taskflow.shared.security.AuthenticatedUser;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    /** The caller's own notifications, newest first. The user comes from the token, not the URL. */
    @GetMapping
    public List<Notification> mine(@AuthenticationPrincipal AuthenticatedUser user) {
        return notificationService.listForUser(user.userId());
    }

    @PatchMapping("/{id}/read")
    public ResponseEntity<Void> markRead(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long id) {
        notificationService.markRead(id, user.userId());
        return ResponseEntity.noContent().build();
    }
}
