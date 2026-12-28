package com.brackethub.statistics.dto.response;

public record PlacementResponse(
        int rank,
        long teamId,
        String teamName
) {
}
