package com.brackethub.tournament.format;

import com.brackethub.tournament.entity.MatchSlot;
import com.brackethub.tournament.entity.MatchStatus;

public record MatchPlan(
        MatchPosition position,
        Long teamAId,
        Long teamBId,
        MatchPosition nextPosition,
        MatchSlot nextSlot
) {

    public MatchStatus initialStatus() {
        return teamAId != null && teamBId != null ? MatchStatus.READY : MatchStatus.PENDING;
    }
}
