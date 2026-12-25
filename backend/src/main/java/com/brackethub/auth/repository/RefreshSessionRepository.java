package com.brackethub.auth.repository;

import com.brackethub.auth.entity.RefreshSession;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class RefreshSessionRepository {

    private final JdbcClient jdbcClient;

    public RefreshSessionRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public void insert(long userId, String tokenHash, OffsetDateTime expiresAt) {
        jdbcClient.sql("""
                        INSERT INTO refresh_sessions (user_id, token_hash, expires_at)
                        VALUES (:userId, :tokenHash, :expiresAt)
                        """)
                .param("userId", userId)
                .param("tokenHash", tokenHash)
                .param("expiresAt", expiresAt)
                .update();
    }

    public Optional<RefreshSession> findValidByTokenHash(String tokenHash, OffsetDateTime now) {
        return jdbcClient.sql("""
                        SELECT session_id, user_id, expires_at FROM refresh_sessions
                        WHERE token_hash = :tokenHash AND expires_at > :now
                        """)
                .param("tokenHash", tokenHash)
                .param("now", now)
                .query(RefreshSessionRepository::mapSession)
                .optional();
    }

    public int deleteById(long sessionId) {
        return jdbcClient.sql("DELETE FROM refresh_sessions WHERE session_id = :sessionId")
                .param("sessionId", sessionId)
                .update();
    }

    public void deleteByTokenHash(String tokenHash) {
        jdbcClient.sql("DELETE FROM refresh_sessions WHERE token_hash = :tokenHash")
                .param("tokenHash", tokenHash)
                .update();
    }

    public void deleteAllByUserId(long userId) {
        jdbcClient.sql("DELETE FROM refresh_sessions WHERE user_id = :userId")
                .param("userId", userId)
                .update();
    }

    public void deleteExpiredByUserId(long userId, OffsetDateTime now) {
        jdbcClient.sql("DELETE FROM refresh_sessions WHERE user_id = :userId AND expires_at <= :now")
                .param("userId", userId)
                .param("now", now)
                .update();
    }

    private static RefreshSession mapSession(ResultSet rs, int rowNum) throws SQLException {
        return new RefreshSession(
                rs.getLong("session_id"),
                rs.getLong("user_id"),
                rs.getObject("expires_at", OffsetDateTime.class)
        );
    }
}