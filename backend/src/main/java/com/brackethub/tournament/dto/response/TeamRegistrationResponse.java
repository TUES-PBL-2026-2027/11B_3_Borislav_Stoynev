package com.brackethub.tournament.dto.response;

import com.brackethub.tournament.api.TournamentStatus;
import com.brackethub.tournament.entity.Registration;
import com.brackethub.tournament.entity.RegistrationStatus;
import com.brackethub.tournament.entity.Tournament;
import java.time.OffsetDateTime;

public record TeamRegistrationResponse(
        long tournamentId,
        String tournamentName,
        TournamentStatus tournamentStatus,
        RegistrationStatus status,
        OffsetDateTime registeredAt,
        OffsetDateTime reviewedAt
) {

    public static TeamRegistrationResponse from(Registration registration, Tournament tournament) {
        return new TeamRegistrationResponse(
                tournament.id(),
                tournament.name(),
                tournament.status(),
                registration.status(),
                registration.registeredAt(),
                registration.reviewedAt()
        );
    }
}
