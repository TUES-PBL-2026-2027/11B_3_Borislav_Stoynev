package com.brackethub.tournament.format;

import com.brackethub.tournament.api.TournamentFormat;

public interface TournamentFormatStrategy {

    TournamentFormat format();

    boolean isValidTeamCount(int teamCount);

    String teamCountRule();
}
