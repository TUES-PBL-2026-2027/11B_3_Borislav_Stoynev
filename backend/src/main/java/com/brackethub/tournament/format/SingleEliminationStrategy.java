package com.brackethub.tournament.format;

import com.brackethub.tournament.api.TournamentFormat;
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
}
