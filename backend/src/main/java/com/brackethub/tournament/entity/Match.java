package com.brackethub.tournament.entity;

import java.time.OffsetDateTime;

public record Match(
        long id,
        long tournamentId,
        int roundNumber,
        int matchNumber,
        Long teamAId,
        Long teamBId,
        Integer scoreA,
        Integer scoreB,
        MatchStatus status,
        Long nextMatchId,
        MatchSlot nextMatchSlot,
        OffsetDateTime scheduledAt,
        OffsetDateTime confirmedAt
) {

    public boolean hasStatus(MatchStatus expected) {
        return status == expected;
    }

    public Long winnerTeamId() {
        if (status != MatchStatus.COMPLETED || scoreA.equals(scoreB)) {
            return null;
        }
        return scoreA > scoreB ? teamAId : teamBId;
    }
}
