package com.brackethub.auth.entity;

import java.time.OffsetDateTime;

public record User(
        long id,
        String username,
        String email,
        String passwordHash,
        Role role,
        OffsetDateTime createdAt
) {
}