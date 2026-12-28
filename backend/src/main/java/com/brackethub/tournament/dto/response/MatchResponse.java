package com.brackethub.tournament.dto.response;

import com.brackethub.tournament.entity.Match;
import com.brackethub.tournament.entity.MatchSlot;
import com.brackethub.tournament.entity.MatchStatus;
import java.time.OffsetDateTime;

public record MatchResponse(
        long id,
        int roundNumber,
        int matchNumber,
        Long teamAId,
        String teamAName,
        Long teamBId,
        String teamBName,
        Integer scoreA,
        Integer scoreB,
        MatchStatus status,
        Long winnerTeamId,
        Long nextMatchId,
        MatchSlot nextMatchSlot,
        OffsetDateTime scheduledAt,
        OffsetDateTime confirmedAt
) {

    public static MatchResponse from(Match match, String teamAName, String teamBName) {
        return new MatchResponse(
                match.id(),
                match.roundNumber(),
                match.matchNumber(),
                match.teamAId(),
                teamAName,
                match.teamBId(),
                teamBName,
                match.scoreA(),
                match.scoreB(),
                match.status(),
                match.winnerTeamId(),
                match.nextMatchId(),
                match.nextMatchSlot(),
                match.scheduledAt(),
                match.confirmedAt()
        );
    }
}
