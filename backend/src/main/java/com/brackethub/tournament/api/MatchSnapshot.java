package com.brackethub.tournament.api;

public record MatchSnapshot(
        Long teamAId,
        Long teamBId,
        Integer scoreA,
        Integer scoreB,
        boolean completed
) {
}
