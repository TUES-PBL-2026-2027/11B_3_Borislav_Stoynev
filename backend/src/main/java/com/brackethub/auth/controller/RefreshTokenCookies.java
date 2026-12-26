package com.brackethub.auth.controller;

import com.brackethub.config.security.RefreshTokenProperties;
import java.time.Duration;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

@Component
public class RefreshTokenCookies {

    public static final String NAME = "refresh_token";
    private static final String PATH = "/api/v1/auth";

    private final RefreshTokenProperties refreshTokenProperties;

    public RefreshTokenCookies(RefreshTokenProperties refreshTokenProperties) {
        this.refreshTokenProperties = refreshTokenProperties;
    }

    public String create(String token) {
        return build(token, refreshTokenProperties.ttl());
    }

    public String clear() {
        return build("", Duration.ZERO);
    }

    private String build(String value, Duration maxAge) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(refreshTokenProperties.cookieSecure())
                .sameSite("Strict")
                .path(PATH)
                .maxAge(maxAge)
                .build()
                .toString();
    }
}