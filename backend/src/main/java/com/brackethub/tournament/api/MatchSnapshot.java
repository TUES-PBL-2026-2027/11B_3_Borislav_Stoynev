package com.brackethub.tournament.api;

public record MatchSnapshot(
        long tournamentId,
        Long teamAId,
        Long teamBId,
        Integer scoreA,
        Integer scoreB,
        boolean completed
) {
}
