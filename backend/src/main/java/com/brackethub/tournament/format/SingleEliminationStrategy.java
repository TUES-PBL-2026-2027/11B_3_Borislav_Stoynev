package com.brackethub.tournament.format;

import com.brackethub.tournament.api.TournamentFormat;
import com.brackethub.tournament.entity.MatchSlot;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class SingleEliminationStrategy implements TournamentFormatStrategy {

    private static final Set<Integer> VALID_TEAM_COUNTS = Set.of(4, 8, 16);

    @Override
    public TournamentFormat format() {
        return TournamentFormat.SINGLE_ELIMINATION;
    }

    @Override
    public boolean isValidTeamCount(int teamCount) {
        return VALID_TEAM_COUNTS.contains(teamCount);
    }

    @Override
    public String teamCountRule() {
        return "4, 8 or 16 teams";
    }

    @Override
    public boolean allowsDraw() {
        return false;
    }

    @Override
    public List<MatchPlan> generateMatches(List<Long> teamIds) {
        List<Long> shuffledTeamIds = new ArrayList<>(teamIds);
        Collections.shuffle(shuffledTeamIds);
        List<MatchPlan> plans = new ArrayList<>();
        int roundNumber = 1;
        for (int matchCount = teamIds.size() / 2; matchCount >= 1; matchCount /= 2) {
            for (int matchNumber = 1; matchNumber <= matchCount; matchNumber++) {
                MatchPosition position = new MatchPosition(roundNumber, matchNumber);
                Long teamAId = roundNumber == 1 ? shuffledTeamIds.get(2 * matchNumber - 2) : null;
                Long teamBId = roundNumber == 1 ? shuffledTeamIds.get(2 * matchNumber - 1) : null;
                plans.add(matchCount == 1
                        ? new MatchPlan(position, teamAId, teamBId, null, null)
                        : planWithNextMatch(position, teamAId, teamBId));
            }
            roundNumber++;
        }
        return plans;
    }

    private MatchPlan planWithNextMatch(MatchPosition position, Long teamAId, Long teamBId) {
        int matchNumber = position.matchNumber();
        MatchPosition nextPosition = new MatchPosition(position.roundNumber() + 1, (matchNumber + 1) / 2);
        MatchSlot nextSlot = matchNumber % 2 == 1 ? MatchSlot.A : MatchSlot.B;
        return new MatchPlan(position, teamAId, teamBId, nextPosition, nextSlot);
    }
}
