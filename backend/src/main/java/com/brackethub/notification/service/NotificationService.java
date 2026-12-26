package com.brackethub.notification.service;

import com.brackethub.exception.custom.ResourceNotFoundException;
import com.brackethub.notification.entity.Notification;
import com.brackethub.notification.entity.NotificationType;
import com.brackethub.notification.repository.NotificationRepository;
import java.util.Collection;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private static final int INBOX_LIMIT = 50;

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional
    public void notifyUsers(Collection<Long> userIds, NotificationType type, String message, String targetPath) {
        userIds.forEach(userId -> notificationRepository.insert(userId, type, message, targetPath));
    }

    @Transactional(readOnly = true)
    public List<Notification> getInbox(long userId) {
        return notificationRepository.findLatestByUserId(userId, INBOX_LIMIT);
    }

    @Transactional(readOnly = true)
    public long countUnread(long userId) {
        return notificationRepository.countUnreadByUserId(userId);
    }

    @Transactional
    public void markRead(long userId, long notificationId) {
        if (notificationRepository.markRead(notificationId, userId) == 0) {
            throw new ResourceNotFoundException("Notification not found");
        }
    }

    @Transactional
    public void delete(long userId, long notificationId) {
        if (notificationRepository.delete(notificationId, userId) == 0) {
            throw new ResourceNotFoundException("Notification not found");
        }
    }
}
