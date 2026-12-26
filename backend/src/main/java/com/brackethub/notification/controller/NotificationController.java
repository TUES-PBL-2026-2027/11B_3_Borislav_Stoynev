package com.brackethub.notification.controller;

import com.brackethub.notification.dto.response.NotificationResponse;
import com.brackethub.notification.dto.response.UnreadCountResponse;
import com.brackethub.notification.service.NotificationService;
import com.brackethub.security.CurrentUser;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public ResponseEntity<List<NotificationResponse>> getInbox(@CurrentUser Long userId) {
        List<NotificationResponse> response = notificationService.getInbox(userId).stream()
                .map(NotificationResponse::from)
                .toList();
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    @GetMapping("/unread-count")
    public ResponseEntity<UnreadCountResponse> countUnread(@CurrentUser Long userId) {
        UnreadCountResponse response = new UnreadCountResponse(notificationService.countUnread(userId));
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    @PatchMapping("/{notificationId}/read")
    public ResponseEntity<Void> markRead(@CurrentUser Long userId, @PathVariable long notificationId) {
        notificationService.markRead(userId, notificationId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    @DeleteMapping("/{notificationId}")
    public ResponseEntity<Void> delete(@CurrentUser Long userId, @PathVariable long notificationId) {
        notificationService.delete(userId, notificationId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}
