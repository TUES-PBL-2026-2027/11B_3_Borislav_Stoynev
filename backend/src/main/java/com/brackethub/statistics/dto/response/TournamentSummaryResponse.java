package com.brackethub.statistics.dto.response;

import com.brackethub.tournament.api.TournamentFormat;
import com.brackethub.tournament.api.TournamentStatus;
import java.util.List;

public record TournamentSummaryResponse(
        long tournamentId,
        String tournamentName,
        TournamentFormat format,
        TournamentStatus status,
        int teamCount,
        int totalMatches,
        int completedMatches,
        int remainingMatches,
        List<PlacementResponse> finalPlacements
) {
}
