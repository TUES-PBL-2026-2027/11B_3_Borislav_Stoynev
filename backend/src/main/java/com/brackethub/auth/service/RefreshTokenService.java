package com.brackethub.auth.service;

import com.brackethub.auth.entity.RefreshSession;
import com.brackethub.auth.repository.RefreshSessionRepository;
import com.brackethub.config.security.RefreshTokenProperties;
import com.brackethub.exception.custom.InvalidRefreshTokenException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.stereotype.Service;

@Service
public class RefreshTokenService {

    private static final int TOKEN_BYTES = 32;

    private final RefreshSessionRepository sessionRepository;
    private final RefreshTokenProperties refreshTokenProperties;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    public RefreshTokenService(RefreshSessionRepository sessionRepository,
                               RefreshTokenProperties refreshTokenProperties,
                               Clock clock) {
        this.sessionRepository = sessionRepository;
        this.refreshTokenProperties = refreshTokenProperties;
        this.clock = clock;
    }

    public String createSession(long userId) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        sessionRepository.deleteExpiredByUserId(userId, now);
        String token = generateToken();
        sessionRepository.insert(userId, hash(token), now.plus(refreshTokenProperties.ttl()));
        return token;
    }

    public long consume(String token) {
        RefreshSession session = sessionRepository.findValidByTokenHash(hash(token), OffsetDateTime.now(clock))
                .orElseThrow(() -> new InvalidRefreshTokenException("Refresh token is invalid or expired"));
        if (sessionRepository.deleteById(session.id()) == 0) {
            throw new InvalidRefreshTokenException("Refresh token is invalid or expired");
        }
        return session.userId();
    }

    public void revoke(String token) {
        sessionRepository.deleteByTokenHash(hash(token));
    }

    public void revokeAll(long userId) {
        sessionRepository.deleteAllByUserId(userId);
    }

    private String generateToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);
        }
    }
}