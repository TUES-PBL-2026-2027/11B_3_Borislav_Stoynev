package com.brackethub.notification.dto.response;

import com.brackethub.notification.entity.Notification;
import com.brackethub.notification.entity.NotificationType;
import java.time.OffsetDateTime;

public record NotificationResponse(
        long id,
        NotificationType type,
        String message,
        String targetPath,
        OffsetDateTime createdAt,
        OffsetDateTime readAt
) {

    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(
                notification.id(),
                notification.type(),
                notification.message(),
                notification.targetPath(),
                notification.createdAt(),
                notification.readAt()
        );
    }
}
