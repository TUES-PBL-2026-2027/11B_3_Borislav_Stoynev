package com.brackethub.tournament.api.event;

import java.util.List;

public record TournamentStartedEvent(
        long tournamentId,
        String tournamentName,
        List<Long> captainIds
) {
}
