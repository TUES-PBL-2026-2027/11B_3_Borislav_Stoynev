package com.brackethub.tournament.dto.response;

import com.brackethub.tournament.api.TournamentFormat;
import com.brackethub.tournament.api.TournamentStatus;
import java.time.OffsetDateTime;

public record TournamentResponse(
        long id,
        String name,
        String description,
        long sportId,
        String sportName,
        TournamentFormat format,
        TournamentStatus status,
        int capacity,
        int approvedTeamCount,
        int minTeamSize,
        int maxTeamSize,
        OffsetDateTime registrationDeadline,
        OffsetDateTime plannedStartAt,
        OffsetDateTime createdAt,
        long organizerId,
        String organizerUsername
) {
}
