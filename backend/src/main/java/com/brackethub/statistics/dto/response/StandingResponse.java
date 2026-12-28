package com.brackethub.statistics.dto.response;

public record StandingResponse(
        int rank,
        long teamId,
        String teamName,
        int played,
        int wins,
        int draws,
        int losses,
        int scored,
        int conceded,
        int difference,
        int points
) {
}
