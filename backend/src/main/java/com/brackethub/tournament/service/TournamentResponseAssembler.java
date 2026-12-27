package com.brackethub.tournament.service;

import com.brackethub.auth.api.UserApi;
import com.brackethub.team.api.TeamApi;
import com.brackethub.tournament.dto.response.TournamentResponse;
import com.brackethub.tournament.entity.Tournament;
import com.brackethub.tournament.repository.RegistrationRepository;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class TournamentResponseAssembler {

    private final TeamApi teamApi;
    private final UserApi userApi;
    private final RegistrationRepository registrationRepository;

    public TournamentResponseAssembler(TeamApi teamApi,
        UserApi userApi,
        RegistrationRepository registrationRepository) {
        this.teamApi = teamApi;
        this.userApi = userApi;
        this.registrationRepository = registrationRepository;
    }

    public TournamentResponse toResponse(Tournament tournament) {
        return toResponses(List.of(tournament)).getFirst();
    }

    public List<TournamentResponse> toResponses(List<Tournament> tournaments) {
        List<Long> tournamentIds = tournaments.stream().map(Tournament::id).toList();
        Set<Long> organizerIds = tournaments.stream()
                .map(Tournament::organizerId)
                .collect(Collectors.toSet());
        Map<Long, String> organizerNames = userApi.findUsernames(organizerIds);
        Map<Long, String> sportNames = teamApi.findSportNames();
        Map<Long, Integer> approvedCounts = registrationRepository.countApprovedByTournamentIds(tournamentIds);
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
                        approvedCounts.getOrDefault(tournament.id(), 0),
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
