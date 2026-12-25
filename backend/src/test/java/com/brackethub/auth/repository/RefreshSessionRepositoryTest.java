package com.brackethub.auth.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.brackethub.IntegrationTest;
import com.brackethub.auth.entity.RefreshSession;
import com.brackethub.auth.entity.Role;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

class RefreshSessionRepositoryTest extends IntegrationTest {

    @Autowired
    private RefreshSessionRepository sessionRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JdbcClient jdbcClient;

    private long userId;
    private OffsetDateTime now;

    @BeforeEach
    void createUser() {
        String username = unique("henry");
        userId = userRepository.insert(username, username + "@example.com", "hash", Role.USER);
        now = OffsetDateTime.now();
    }

    @Test
    void findsValidSessionByTokenHash() {
        String tokenHash = unique("hash");
        sessionRepository.insert(userId, tokenHash, now.plusDays(7));

        RefreshSession session = sessionRepository.findValidByTokenHash(tokenHash, now).orElseThrow();

        assertThat(session.userId()).isEqualTo(userId);
    }

    @Test
    void doesNotFindExpiredSession() {
        String tokenHash = unique("hash");
        sessionRepository.insert(userId, tokenHash, now.plusHours(1));

        assertThat(sessionRepository.findValidByTokenHash(tokenHash, now.plusHours(2))).isEmpty();
    }

    @Test
    void deletesSessionOnlyOnce() {
        String tokenHash = unique("hash");
        sessionRepository.insert(userId, tokenHash, now.plusDays(7));
        long sessionId = sessionRepository.findValidByTokenHash(tokenHash, now).orElseThrow().id();

        assertThat(sessionRepository.deleteById(sessionId)).isEqualTo(1);
        assertThat(sessionRepository.deleteById(sessionId)).isEqualTo(0);
    }

    @Test
    void deletesOnlyExpiredSessionsOfUser() {
        String expiredHash = unique("hash");
        String validHash = unique("hash");
        sessionRepository.insert(userId, expiredHash, now.plusHours(1));
        sessionRepository.insert(userId, validHash, now.plusDays(7));

        sessionRepository.deleteExpiredByUserId(userId, now.plusHours(2));

        assertThat(sessionRepository.findValidByTokenHash(expiredHash, now)).isEmpty();
        assertThat(sessionRepository.findValidByTokenHash(validHash, now)).isPresent();
    }

    @Test
    void deletesSessionsWhenUserIsDeleted() {
        String tokenHash = unique("hash");
        sessionRepository.insert(userId, tokenHash, now.plusDays(7));

        jdbcClient.sql("DELETE FROM users WHERE user_id = :userId").param("userId", userId).update();

        assertThat(sessionRepository.findValidByTokenHash(tokenHash, now)).isEmpty();
    }
}