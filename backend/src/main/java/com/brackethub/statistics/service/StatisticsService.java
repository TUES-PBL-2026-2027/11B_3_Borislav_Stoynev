package com.brackethub.statistics.service;

import com.brackethub.exception.custom.InvalidStateException;
import com.brackethub.statistics.dto.response.StandingResponse;
import com.brackethub.team.api.TeamApi;
import com.brackethub.team.api.TeamSnapshot;
import com.brackethub.tournament.api.MatchSnapshot;
import com.brackethub.tournament.api.TournamentApi;
import com.brackethub.tournament.api.TournamentFormat;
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

    private Map<Long, String> findTeamNames(long tournamentId) {
        return teamApi.getTeams(tournamentApi.findApprovedTeamIds(tournamentId)).stream()
                .collect(Collectors.toMap(TeamSnapshot::id, TeamSnapshot::name));
    }
}
