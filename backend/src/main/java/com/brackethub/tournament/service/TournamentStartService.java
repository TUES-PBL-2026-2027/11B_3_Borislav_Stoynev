package com.brackethub.tournament.service;

import com.brackethub.exception.custom.InvalidStateException;
import com.brackethub.team.api.TeamApi;
import com.brackethub.team.api.TeamSnapshot;
import com.brackethub.tournament.api.TournamentStatus;
import com.brackethub.tournament.api.event.RegistrationRejectedEvent;
import com.brackethub.tournament.api.event.TournamentStartedEvent;
import com.brackethub.tournament.dto.response.TournamentResponse;
import com.brackethub.tournament.entity.Registration;
import com.brackethub.tournament.entity.RegistrationStatus;
import com.brackethub.tournament.entity.Tournament;
import com.brackethub.tournament.format.MatchPlan;
import com.brackethub.tournament.format.MatchPosition;
import com.brackethub.tournament.format.TournamentFormatStrategy;
import com.brackethub.tournament.format.TournamentFormats;
import com.brackethub.tournament.repository.MatchRepository;
import com.brackethub.tournament.repository.RegistrationRepository;
import com.brackethub.tournament.repository.TournamentRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TournamentStartService {

    private final TournamentRepository tournamentRepository;
    private final RegistrationRepository registrationRepository;
    private final MatchRepository matchRepository;
    private final TournamentGuard tournamentGuard;
    private final TeamEligibilityChecker eligibilityChecker;
    private final TournamentResponseAssembler responseAssembler;
    private final TournamentFormats formats;
    private final TeamApi teamApi;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    public TournamentStartService(TournamentRepository tournamentRepository,
        RegistrationRepository registrationRepository,
        MatchRepository matchRepository,
        TournamentGuard tournamentGuard,
        TeamEligibilityChecker eligibilityChecker,
        TournamentResponseAssembler responseAssembler,
        TournamentFormats formats,
        TeamApi teamApi,
        ApplicationEventPublisher eventPublisher,
        Clock clock) {
        this.tournamentRepository = tournamentRepository;
        this.registrationRepository = registrationRepository;
        this.matchRepository = matchRepository;
        this.tournamentGuard = tournamentGuard;
        this.eligibilityChecker = eligibilityChecker;
        this.responseAssembler = responseAssembler;
        this.formats = formats;
        this.teamApi = teamApi;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    @Transactional
    public TournamentResponse startTournament(long organizerId, long tournamentId) {
        Tournament tournament = tournamentGuard.lockOwnTournament(tournamentId, organizerId);
        tournamentGuard.requireStatus(tournament, TournamentStatus.REGISTRATION_OPEN,
                "Only a tournament that is open for registration can be started");
        if (!tournament.isDeadlinePassed(OffsetDateTime.now(clock))) {
            throw new InvalidStateException("The tournament can be started only after the registration deadline");
        }
        List<Registration> registrations = registrationRepository.findByTournamentId(tournamentId);
        List<Long> approvedTeamIds = findTeamIds(registrations, RegistrationStatus.APPROVED);
        List<Long> pendingTeamIds = findTeamIds(registrations, RegistrationStatus.PENDING);
        TournamentFormatStrategy strategy = formats.of(tournament.format());
        if (!strategy.isValidTeamCount(approvedTeamIds.size())) {
            throw new InvalidStateException("The tournament needs " + strategy.teamCountRule()
                    + " to start, approved so far: " + approvedTeamIds.size());
        }
        List<TeamSnapshot> approvedTeams = teamApi.lockTeams(approvedTeamIds);
        approvedTeams.forEach(team -> eligibilityChecker.check(tournament, team));

        registrationRepository.rejectAllPending(tournamentId);
        saveMatches(tournamentId, strategy.generateMatches(approvedTeamIds));
        tournamentRepository.updateStatus(tournamentId, TournamentStatus.IN_PROGRESS);
        publishEvents(tournament, approvedTeams, teamApi.getTeams(pendingTeamIds));
        return responseAssembler.toResponse(tournamentGuard.getTournament(tournamentId));
    }

    private List<Long> findTeamIds(List<Registration> registrations, RegistrationStatus status) {
        return registrations.stream()
                .filter(registration -> registration.status() == status)
                .map(Registration::teamId)
                .toList();
    }

    private void saveMatches(long tournamentId, List<MatchPlan> plans) {
        Map<MatchPosition, Long> matchIds = new HashMap<>();
        for (MatchPlan plan : plans.reversed()) {
            Long nextMatchId = matchIds.get(plan.nextPosition());
            matchIds.put(plan.position(), matchRepository.insert(tournamentId, plan, nextMatchId));
        }
    }

    private void publishEvents(Tournament tournament, List<TeamSnapshot> approvedTeams,
        List<TeamSnapshot> rejectedTeams) {
        rejectedTeams.forEach(team -> eventPublisher.publishEvent(new RegistrationRejectedEvent(
                tournament.id(), tournament.name(), team.name(), team.captainId())));
        List<Long> captainIds = approvedTeams.stream().map(TeamSnapshot::captainId).toList();
        eventPublisher.publishEvent(new TournamentStartedEvent(tournament.id(), tournament.name(), captainIds));
    }
}
