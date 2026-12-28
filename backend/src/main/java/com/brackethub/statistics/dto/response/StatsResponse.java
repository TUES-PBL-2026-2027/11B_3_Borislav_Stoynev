package com.brackethub.statistics.dto.response;

public record StatsResponse(
        int played,
        int wins,
        int draws,
        int losses,
        int scored,
        int conceded,
        int difference
) {
}
