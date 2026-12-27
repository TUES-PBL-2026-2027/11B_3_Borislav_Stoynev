package com.brackethub.tournament.entity;

import java.time.OffsetDateTime;

public record Registration(
        long tournamentId,
        long teamId,
        RegistrationStatus status,
        OffsetDateTime registeredAt,
        OffsetDateTime reviewedAt
) {

    public boolean isActive() {
        return status == RegistrationStatus.PENDING || status == RegistrationStatus.APPROVED;
    }
}
