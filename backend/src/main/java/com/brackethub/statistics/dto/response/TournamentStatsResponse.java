package com.brackethub.statistics.dto.response;

import com.brackethub.tournament.api.TournamentFormat;
import com.brackethub.tournament.api.TournamentStatus;

public record TournamentStatsResponse(
        long tournamentId,
        String tournamentName,
        TournamentFormat format,
        TournamentStatus status,
        StatsResponse stats
) {
}
