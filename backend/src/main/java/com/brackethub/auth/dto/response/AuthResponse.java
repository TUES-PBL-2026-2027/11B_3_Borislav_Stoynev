package com.brackethub.auth.dto.response;

import com.brackethub.auth.service.AuthSession;

public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        UserResponse user
) {

    public static AuthResponse from(AuthSession session) {
        return new AuthResponse(
                session.accessToken().value(),
                "Bearer",
                session.accessToken().expiresInSeconds(),
                UserResponse.from(session.user())
        );
    }
}