package com.brackethub.tournament.api.event;

import java.util.List;

public record MatchCompletedEvent(
        long tournamentId,
        String tournamentName,
        String teamAName,
        String teamBName,
        int scoreA,
        int scoreB,
        List<Long> captainIds
) {
}
