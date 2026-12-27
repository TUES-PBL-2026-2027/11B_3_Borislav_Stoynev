package com.brackethub.tournament.format;

import com.brackethub.tournament.api.TournamentFormat;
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
}
