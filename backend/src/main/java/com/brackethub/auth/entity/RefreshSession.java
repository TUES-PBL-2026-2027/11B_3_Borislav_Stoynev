package com.brackethub.auth.entity;

import java.time.OffsetDateTime;

public record RefreshSession(
        long id,
        long userId,
        OffsetDateTime expiresAt
) {
}