package com.brackethub.tournament.service;

import com.brackethub.auth.api.UserApi;
import com.brackethub.team.api.TeamApi;
import com.brackethub.tournament.dto.response.TournamentResponse;
import com.brackethub.tournament.entity.Tournament;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class TournamentResponseAssembler {

    private final TeamApi teamApi;
    private final UserApi userApi;

    public TournamentResponseAssembler(TeamApi teamApi, UserApi userApi) {
        this.teamApi = teamApi;
        this.userApi = userApi;
    }

    public TournamentResponse toResponse(Tournament tournament) {
        return toResponses(List.of(tournament)).getFirst();
    }

    public List<TournamentResponse> toResponses(List<Tournament> tournaments) {
        Set<Long> organizerIds = tournaments.stream()
                .map(Tournament::organizerId)
                .collect(Collectors.toSet());
        Map<Long, String> organizerNames = userApi.findUsernames(organizerIds);
        Map<Long, String> sportNames = teamApi.findSportNames();
        return tournaments.stream()
                .map(tournament -> new TournamentResponse(
                        tournament.id(),
                        tournament.name(),
                        tournament.description(),
                        tournament.sportId(),
                        sportNames.get(tournament.sportId()),
                        tournament.format(),
                        tournament.status(),
                        tournament.capacity(),
                        tournament.minTeamSize(),
                        tournament.maxTeamSize(),
                        tournament.registrationDeadline(),
                        tournament.plannedStartAt(),
                        tournament.createdAt(),
                        tournament.organizerId(),
                        organizerNames.get(tournament.organizerId())
                ))
                .toList();
    }
}
