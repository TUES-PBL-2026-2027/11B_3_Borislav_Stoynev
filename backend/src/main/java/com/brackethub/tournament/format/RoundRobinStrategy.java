package com.brackethub.tournament.format;

import com.brackethub.tournament.api.TournamentFormat;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class RoundRobinStrategy implements TournamentFormatStrategy {

    private static final int MIN_TEAMS = 3;
    private static final int MAX_TEAMS = 8;

    @Override
    public TournamentFormat format() {
        return TournamentFormat.ROUND_ROBIN;
    }

    @Override
    public boolean isValidTeamCount(int teamCount) {
        return teamCount >= MIN_TEAMS && teamCount <= MAX_TEAMS;
    }

    @Override
    public String teamCountRule() {
        return "between " + MIN_TEAMS + " and " + MAX_TEAMS + " teams";
    }

    @Override
    public boolean allowsDraw() {
        return true;
    }

    @Override
    public List<MatchPlan> generateMatches(List<Long> teamIds) {
        List<Long> circle = new ArrayList<>(teamIds);
        if (circle.size() % 2 == 1) {
            circle.add(null);
        }
        int roundCount = circle.size() - 1;
        List<MatchPlan> plans = new ArrayList<>();
        for (int roundNumber = 1; roundNumber <= roundCount; roundNumber++) {
            plans.addAll(pairTeams(circle, roundNumber));
            circle.add(1, circle.removeLast());
        }
        return plans;
    }

    private List<MatchPlan> pairTeams(List<Long> circle, int roundNumber) {
        List<MatchPlan> plans = new ArrayList<>();
        for (int i = 0; i < circle.size() / 2; i++) {
            Long teamAId = circle.get(i);
            Long teamBId = circle.get(circle.size() - 1 - i);
            if (teamAId != null && teamBId != null) {
                MatchPosition position = new MatchPosition(roundNumber, plans.size() + 1);
                plans.add(new MatchPlan(position, teamAId, teamBId, null, null));
            }
        }
        return plans;
    }
}
