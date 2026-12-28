package com.brackethub.tournament.format;

import com.brackethub.tournament.api.TournamentFormat;
import java.util.List;

public interface TournamentFormatStrategy {

    TournamentFormat format();

    boolean isValidTeamCount(int teamCount);

    String teamCountRule();

    boolean allowsDraw();

    List<MatchPlan> generateMatches(List<Long> teamIds);
}
