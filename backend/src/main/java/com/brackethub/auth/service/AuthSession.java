package com.brackethub.auth.service;

import com.brackethub.auth.entity.User;

public record AuthSession(
        User user,
        AccessToken accessToken,
        String refreshToken
) {
}