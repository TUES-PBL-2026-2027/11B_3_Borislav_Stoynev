package com.brackethub.tournament.entity;

public enum MatchStatus {
    PENDING,
    READY,
    COMPLETED;

    public static MatchStatus forTeams(Long teamAId, Long teamBId) {
        return teamAId != null && teamBId != null ? READY : PENDING;
    }
}
