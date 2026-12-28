package com.brackethub.statistics.service;

import com.brackethub.exception.custom.InvalidStateException;
import com.brackethub.statistics.dto.response.PlacementResponse;
import com.brackethub.statistics.dto.response.StandingResponse;
import com.brackethub.statistics.dto.response.StatsResponse;
import com.brackethub.statistics.dto.response.TeamStatisticsResponse;
import com.brackethub.statistics.dto.response.TournamentStatsResponse;
import com.brackethub.statistics.dto.response.TournamentSummaryResponse;
import com.brackethub.team.api.TeamApi;
import com.brackethub.team.api.TeamSnapshot;
import com.brackethub.tournament.api.MatchSnapshot;
import com.brackethub.tournament.api.TournamentApi;
import com.brackethub.tournament.api.TournamentFormat;
import com.brackethub.tournament.api.TournamentSnapshot;
import com.brackethub.tournament.api.TournamentStatus;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StatisticsService {

    private final TournamentApi tournamentApi;
    private final TeamApi teamApi;
    private final StandingsCalculator standingsCalculator;

    public StatisticsService(TournamentApi tournamentApi,
        TeamApi teamApi,
        StandingsCalculator standingsCalculator) {
        this.tournamentApi = tournamentApi;
        this.teamApi = teamApi;
        this.standingsCalculator = standingsCalculator;
    }

    @Transactional(readOnly = true)
    public List<StandingResponse> getStandings(long tournamentId) {
        if (tournamentApi.getPublishedTournament(tournamentId).format() != TournamentFormat.ROUND_ROBIN) {
            throw new InvalidStateException("Standings are available only for round-robin tournaments");
        }
        List<MatchSnapshot> matches = tournamentApi.findMatches(tournamentId);
        return standingsCalculator.calculate(findTeamNames(tournamentId), matches);
    }

    @Transactional(readOnly = true)
    public TournamentSummaryResponse getSummary(long tournamentId) {
        TournamentSnapshot tournament = tournamentApi.getPublishedTournament(tournamentId);
        List<MatchSnapshot> matches = tournamentApi.findMatches(tournamentId);
        Map<Long, String> teamNames = findTeamNames(tournamentId);
        int completedMatches = (int) matches.stream().filter(MatchSnapshot::completed).count();
        return new TournamentSummaryResponse(
                tournament.id(),
                tournament.name(),
                tournament.format(),
                tournament.status(),
                teamNames.size(),
                matches.size(),
                completedMatches,
                matches.size() - completedMatches,
                findFinalPlacements(tournament, teamNames, matches)
        );
    }

    @Transactional(readOnly = true)
    public TeamStatisticsResponse getTeamStatistics(long teamId) {
        TeamSnapshot team = teamApi.getTeam(teamId);
        List<MatchSnapshot> matches = tournamentApi.findCompletedMatchesOfTeam(teamId);
        Map<Long, List<MatchSnapshot>> matchesByTournament = matches.stream()
                .collect(Collectors.groupingBy(MatchSnapshot::tournamentId));
        List<TournamentStatsResponse> tournaments = tournamentApi.findStartedTournamentsOfTeam(teamId).stream()
                .map(tournament -> new TournamentStatsResponse(
                        tournament.id(),
                        tournament.name(),
                        tournament.format(),
                        tournament.status(),
                        toStats(teamId, matchesByTournament.getOrDefault(tournament.id(), List.of()))
                ))
                .toList();
        return new TeamStatisticsResponse(teamId, team.name(), toStats(teamId, matches), tournaments);
    }

    private List<PlacementResponse> findFinalPlacements(TournamentSnapshot tournament,
        Map<Long, String> teamNames, List<MatchSnapshot> matches) {
        if (tournament.status() != TournamentStatus.COMPLETED) {
            return List.of();
        }
        if (tournament.format() == TournamentFormat.ROUND_ROBIN) {
            return standingsCalculator.calculate(teamNames, matches).stream()
                    .map(standing -> new PlacementResponse(
                            standing.rank(), standing.teamId(), standing.teamName()))
                    .toList();
        }
        MatchSnapshot finalMatch = matches.getLast();
        boolean teamAWon = finalMatch.scoreA() > finalMatch.scoreB();
        Long winnerId = teamAWon ? finalMatch.teamAId() : finalMatch.teamBId();
        Long runnerUpId = teamAWon ? finalMatch.teamBId() : finalMatch.teamAId();
        return List.of(
                new PlacementResponse(1, winnerId, teamNames.get(winnerId)),
                new PlacementResponse(2, runnerUpId, teamNames.get(runnerUpId)));
    }

    private StatsResponse toStats(long teamId, List<MatchSnapshot> matches) {
        TeamTally tally = new TeamTally(teamId);
        matches.forEach(tally::addMatch);
        return new StatsResponse(
                tally.played(),
                tally.wins(),
                tally.draws(),
                tally.losses(),
                tally.scored(),
                tally.conceded(),
                tally.difference()
        );
    }

    private Map<Long, String> findTeamNames(long tournamentId) {
        return teamApi.getTeams(tournamentApi.findApprovedTeamIds(tournamentId)).stream()
                .collect(Collectors.toMap(TeamSnapshot::id, TeamSnapshot::name));
    }
}
