package com.brackethub.tournament.entity;

import com.brackethub.tournament.api.TournamentFormat;
import com.brackethub.tournament.api.TournamentStatus;
import java.time.OffsetDateTime;

public record Tournament(
        long id,
        long organizerId,
        long sportId,
        String name,
        String description,
        TournamentFormat format,
        int capacity,
        int minTeamSize,
        int maxTeamSize,
        OffsetDateTime registrationDeadline,
        OffsetDateTime plannedStartAt,
        TournamentStatus status,
        OffsetDateTime createdAt
) {

    public boolean isOrganizer(Long userId) {
        return userId != null && userId == organizerId;
    }

    public boolean hasStatus(TournamentStatus expected) {
        return status == expected;
    }

    public boolean hasStarted() {
        return status == TournamentStatus.IN_PROGRESS || status == TournamentStatus.COMPLETED;
    }

    public boolean isDeadlinePassed(OffsetDateTime now) {
        return !now.isBefore(registrationDeadline);
    }

    public boolean acceptsTeamSize(int memberCount) {
        return memberCount >= minTeamSize && memberCount <= maxTeamSize;
    }
}
