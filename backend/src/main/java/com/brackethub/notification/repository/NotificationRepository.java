package com.brackethub.notification.repository;

import com.brackethub.notification.entity.Notification;
import com.brackethub.notification.entity.NotificationType;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class NotificationRepository {

    private final JdbcClient jdbcClient;

    public NotificationRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public void insert(long userId, NotificationType type, String message, String targetPath) {
        jdbcClient.sql("""
                        INSERT INTO notifications (user_id, type, message, target_path)
                        VALUES (:userId, :type, :message, :targetPath)
                        """)
                .param("userId", userId)
                .param("type", type.name())
                .param("message", message)
                .param("targetPath", targetPath)
                .update();
    }

    public List<Notification> findLatestByUserId(long userId, int limit) {
        return jdbcClient.sql("""
                        SELECT notification_id, user_id, type, message, target_path, created_at, read_at
                        FROM notifications
                        WHERE user_id = :userId
                        ORDER BY created_at DESC, notification_id DESC
                        LIMIT :limit
                        """)
                .param("userId", userId)
                .param("limit", limit)
                .query(NotificationRepository::mapNotification)
                .list();
    }

    public long countUnreadByUserId(long userId) {
        return jdbcClient.sql("SELECT COUNT(*) FROM notifications WHERE user_id = :userId AND read_at IS NULL")
                .param("userId", userId)
                .query(Long.class)
                .single();
    }

    public int markRead(long notificationId, long userId) {
        return jdbcClient.sql("""
                        UPDATE notifications
                        SET read_at = COALESCE(read_at, CURRENT_TIMESTAMP)
                        WHERE notification_id = :notificationId AND user_id = :userId
                        """)
                .param("notificationId", notificationId)
                .param("userId", userId)
                .update();
    }

    public int delete(long notificationId, long userId) {
        return jdbcClient.sql("DELETE FROM notifications WHERE notification_id = :notificationId AND user_id = :userId")
                .param("notificationId", notificationId)
                .param("userId", userId)
                .update();
    }

    private static Notification mapNotification(ResultSet rs, int rowNum) throws SQLException {
        return new Notification(
                rs.getLong("notification_id"),
                rs.getLong("user_id"),
                NotificationType.valueOf(rs.getString("type")),
                rs.getString("message"),
                rs.getString("target_path"),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("read_at", OffsetDateTime.class)
        );
    }
}
