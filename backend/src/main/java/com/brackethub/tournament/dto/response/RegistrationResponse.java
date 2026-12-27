package com.brackethub.tournament.dto.response;

import com.brackethub.tournament.entity.Registration;
import com.brackethub.tournament.entity.RegistrationStatus;
import java.time.OffsetDateTime;

public record RegistrationResponse(
        long tournamentId,
        long teamId,
        String teamName,
        RegistrationStatus status,
        OffsetDateTime registeredAt,
        OffsetDateTime reviewedAt
) {

    public static RegistrationResponse from(Registration registration, String teamName) {
        return new RegistrationResponse(
                registration.tournamentId(),
                registration.teamId(),
                teamName,
                registration.status(),
                registration.registeredAt(),
                registration.reviewedAt()
        );
    }
}
