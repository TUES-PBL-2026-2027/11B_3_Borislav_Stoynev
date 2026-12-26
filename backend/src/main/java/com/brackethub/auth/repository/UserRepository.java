package com.brackethub.auth.repository;

import com.brackethub.auth.entity.Role;
import com.brackethub.auth.entity.User;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class UserRepository {

    private static final String SELECT_USER =
            "SELECT user_id, username, email, password_hash, role, created_at FROM users";

    private final JdbcClient jdbcClient;

    public UserRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public Optional<User> findById(long userId) {
        return jdbcClient.sql(SELECT_USER + " WHERE user_id = :userId")
                .param("userId", userId)
                .query(UserRepository::mapUser)
                .optional();
    }

    public Optional<User> findByEmail(String email) {
        return jdbcClient.sql(SELECT_USER + " WHERE lower(email) = lower(:email)")
                .param("email", email)
                .query(UserRepository::mapUser)
                .optional();
    }

    public Optional<User> findByUsername(String username) {
        return jdbcClient.sql(SELECT_USER + " WHERE lower(username) = lower(:username)")
                .param("username", username)
                .query(UserRepository::mapUser)
                .optional();
    }

    public List<User> findAll() {
        return jdbcClient.sql(SELECT_USER + " ORDER BY lower(username)")
                .query(UserRepository::mapUser)
                .list();
    }

    public List<User> findAllByIds(Collection<Long> userIds) {
        if (userIds.isEmpty()) {
            return List.of();
        }
        return jdbcClient.sql(SELECT_USER + " WHERE user_id IN (:userIds)")
                .param("userIds", userIds)
                .query(UserRepository::mapUser)
                .list();
    }

    public boolean lockById(long userId) {
        return jdbcClient.sql("SELECT user_id FROM users WHERE user_id = :userId FOR UPDATE")
                .param("userId", userId)
                .query(Long.class)
                .optional()
                .isPresent();
    }

    public boolean existsByUsername(String username) {
        return jdbcClient.sql("SELECT COUNT(*) FROM users WHERE lower(username) = lower(:username)")
                .param("username", username)
                .query(Long.class)
                .single() > 0;
    }

    public boolean existsByUsernameForOtherUser(String username, long userId) {
        return jdbcClient.sql("""
                        SELECT COUNT(*) FROM users
                        WHERE lower(username) = lower(:username) AND user_id <> :userId
                        """)
                .param("username", username)
                .param("userId", userId)
                .query(Long.class)
                .single() > 0;
    }

    public boolean existsByEmail(String email) {
        return jdbcClient.sql("SELECT COUNT(*) FROM users WHERE lower(email) = lower(:email)")
                .param("email", email)
                .query(Long.class)
                .single() > 0;
    }

    public boolean existsByRole(Role role) {
        return jdbcClient.sql("SELECT COUNT(*) FROM users WHERE role = :role")
                .param("role", role.name())
                .query(Long.class)
                .single() > 0;
    }

    public long insert(String username, String email, String passwordHash, Role role) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcClient.sql("""
                        INSERT INTO users (username, email, password_hash, role)
                        VALUES (:username, :email, :passwordHash, :role)
                        """)
                .param("username", username)
                .param("email", email)
                .param("passwordHash", passwordHash)
                .param("role", role.name())
                .update(keyHolder, "user_id");
        return Objects.requireNonNull(keyHolder.getKeyAs(Long.class));
    }

    public void updateUsername(long userId, String username) {
        jdbcClient.sql("UPDATE users SET username = :username WHERE user_id = :userId")
                .param("username", username)
                .param("userId", userId)
                .update();
    }

    public void updatePasswordHash(long userId, String passwordHash) {
        jdbcClient.sql("UPDATE users SET password_hash = :passwordHash WHERE user_id = :userId")
                .param("passwordHash", passwordHash)
                .param("userId", userId)
                .update();
    }

    public void updateRole(long userId, Role role) {
        jdbcClient.sql("UPDATE users SET role = :role WHERE user_id = :userId")
                .param("role", role.name())
                .param("userId", userId)
                .update();
    }

    private static User mapUser(ResultSet rs, int rowNum) throws SQLException {
        return new User(
                rs.getLong("user_id"),
                rs.getString("username"),
                rs.getString("email"),
                rs.getString("password_hash"),
                Role.valueOf(rs.getString("role")),
                rs.getObject("created_at", OffsetDateTime.class)
        );
    }
}