package com.brackethub.notification.entity;

import java.time.OffsetDateTime;

public record Notification(
        long id,
        long userId,
        NotificationType type,
        String message,
        String targetPath,
        OffsetDateTime createdAt,
        OffsetDateTime readAt
) {
}
