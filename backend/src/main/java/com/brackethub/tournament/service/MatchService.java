package com.brackethub.tournament.service;

import com.brackethub.team.api.TeamApi;
import com.brackethub.team.api.TeamSnapshot;
import com.brackethub.tournament.dto.response.MatchResponse;
import com.brackethub.tournament.entity.Match;
import com.brackethub.tournament.repository.MatchRepository;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MatchService {

    private final MatchRepository matchRepository;
    private final TournamentGuard tournamentGuard;
    private final TeamApi teamApi;

    public MatchService(MatchRepository matchRepository, TournamentGuard tournamentGuard, TeamApi teamApi) {
        this.matchRepository = matchRepository;
        this.tournamentGuard = tournamentGuard;
        this.teamApi = teamApi;
    }

    @Transactional(readOnly = true)
    public List<MatchResponse> getMatches(long tournamentId, Long viewerId) {
        tournamentGuard.getVisibleTournament(tournamentId, viewerId);
        return toResponses(matchRepository.findByTournamentId(tournamentId));
    }

    private List<MatchResponse> toResponses(List<Match> matches) {
        Set<Long> teamIds = matches.stream()
                .flatMap(match -> Stream.of(match.teamAId(), match.teamBId()))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> teamNames = teamApi.getTeams(teamIds).stream()
                .collect(Collectors.toMap(TeamSnapshot::id, TeamSnapshot::name));
        return matches.stream()
                .map(match -> MatchResponse.from(
                        match, teamNames.get(match.teamAId()), teamNames.get(match.teamBId())))
                .toList();
    }
}
