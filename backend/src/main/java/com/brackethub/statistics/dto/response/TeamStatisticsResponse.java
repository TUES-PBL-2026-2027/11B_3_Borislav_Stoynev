package com.brackethub.statistics.dto.response;

import java.util.List;

public record TeamStatisticsResponse(
        long teamId,
        String teamName,
        StatsResponse overall,
        List<TournamentStatsResponse> tournaments
) {
}
