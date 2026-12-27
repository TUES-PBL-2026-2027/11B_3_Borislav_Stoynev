package com.brackethub.tournament.api.event;

import java.util.List;

public record TournamentCancelledEvent(
        long tournamentId,
        String tournamentName,
        List<Long> captainIds
) {
}
