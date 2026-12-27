package com.brackethub.tournament.entity;

import com.brackethub.tournament.api.TournamentFormat;
import java.time.OffsetDateTime;

public record TournamentSettings(
        long sportId,
        String name,
        String description,
        TournamentFormat format,
        int capacity,
        int minTeamSize,
        int maxTeamSize,
        OffsetDateTime registrationDeadline,
        OffsetDateTime plannedStartAt
) {
}
