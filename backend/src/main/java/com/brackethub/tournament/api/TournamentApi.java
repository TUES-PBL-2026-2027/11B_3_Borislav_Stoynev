package com.brackethub.tournament.api;

import java.util.List;

public interface TournamentApi {

    TournamentSnapshot getPublishedTournament(long tournamentId);

    List<Long> findApprovedTeamIds(long tournamentId);

    List<MatchSnapshot> findMatches(long tournamentId);

    List<TournamentSnapshot> findStartedTournamentsOfTeam(long teamId);

    List<MatchSnapshot> findCompletedMatchesOfTeam(long teamId);
}
