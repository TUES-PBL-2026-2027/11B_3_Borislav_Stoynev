package com.brackethub.auth.service;

public record AccessToken(
        String value,
        long expiresInSeconds
) {
}