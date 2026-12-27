package com.brackethub.tournament.service;

import com.brackethub.exception.custom.AccessDeniedException;
import com.brackethub.exception.custom.DuplicateResourceException;
import com.brackethub.exception.custom.InvalidStateException;
import com.brackethub.exception.custom.ResourceNotFoundException;
import com.brackethub.team.api.TeamApi;
import com.brackethub.team.api.TeamSnapshot;
import com.brackethub.tournament.api.TournamentStatus;
import com.brackethub.tournament.api.event.RegistrationApprovedEvent;
import com.brackethub.tournament.api.event.RegistrationRejectedEvent;
import com.brackethub.tournament.dto.response.ParticipantResponse;
import com.brackethub.tournament.dto.response.RegistrationResponse;
import com.brackethub.tournament.dto.response.TeamRegistrationResponse;
import com.brackethub.tournament.entity.Registration;
import com.brackethub.tournament.entity.RegistrationStatus;
import com.brackethub.tournament.entity.Tournament;
import com.brackethub.tournament.repository.RegistrationRepository;
import com.brackethub.tournament.repository.TournamentRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RegistrationService {

    private final RegistrationRepository registrationRepository;
    private final TournamentRepository tournamentRepository;
    private final TournamentGuard tournamentGuard;
    private final TeamEligibilityChecker eligibilityChecker;
    private final TeamApi teamApi;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    public RegistrationService(RegistrationRepository registrationRepository,
        TournamentRepository tournamentRepository,
        TournamentGuard tournamentGuard,
        TeamEligibilityChecker eligibilityChecker,
        TeamApi teamApi,
        ApplicationEventPublisher eventPublisher,
        Clock clock) {
        this.registrationRepository = registrationRepository;
        this.tournamentRepository = tournamentRepository;
        this.tournamentGuard = tournamentGuard;
        this.eligibilityChecker = eligibilityChecker;
        this.teamApi = teamApi;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    @Transactional
    public RegistrationResponse submit(long userId, long tournamentId, long teamId) {
        Tournament tournament = tournamentGuard.lockVisibleTournament(tournamentId, userId);
        tournamentGuard.requireStatus(tournament, TournamentStatus.REGISTRATION_OPEN,
                "The tournament is not open for registration");
        if (tournament.isDeadlinePassed(OffsetDateTime.now(clock))) {
            throw new InvalidStateException("The registration deadline has passed");
        }
        TeamSnapshot team = teamApi.lockTeam(teamId);
        requireCaptain(team, userId);
        Optional<Registration> existing = registrationRepository.find(tournamentId, teamId);
        if (existing.isPresent() && existing.get().isActive()) {
            throw new DuplicateResourceException("The team is already registered for this tournament");
        }
        eligibilityChecker.check(tournament, team);
        if (existing.isPresent()) {
            registrationRepository.resubmit(tournamentId, teamId);
        } else {
            registrationRepository.insert(tournamentId, teamId);
        }
        return getResponse(tournamentId, team);
    }

    @Transactional
    public RegistrationResponse withdraw(long userId, long tournamentId, long teamId) {
        Tournament tournament = tournamentGuard.lockVisibleTournament(tournamentId, userId);
        TeamSnapshot team = teamApi.getTeam(teamId);
        requireCaptain(team, userId);
        requireBeforeStart(tournament);
        if (!getRegistration(tournamentId, teamId).isActive()) {
            throw new InvalidStateException("Only a pending or approved registration can be withdrawn");
        }
        registrationRepository.withdraw(tournamentId, teamId);
        return getResponse(tournamentId, team);
    }

    @Transactional
    public RegistrationResponse approve(long organizerId, long tournamentId, long teamId) {
        Tournament tournament = tournamentGuard.lockOwnTournament(tournamentId, organizerId);
        requireBeforeStart(tournament);
        if (getRegistration(tournamentId, teamId).status() != RegistrationStatus.PENDING) {
            throw new InvalidStateException("Only a pending registration can be approved");
        }
        TeamSnapshot team = teamApi.getTeam(teamId);
        eligibilityChecker.check(tournament, team);
        if (countApproved(tournamentId) >= tournament.capacity()) {
            throw new InvalidStateException("The tournament is full");
        }
        registrationRepository.review(tournamentId, teamId, RegistrationStatus.APPROVED);
        eventPublisher.publishEvent(new RegistrationApprovedEvent(
                tournamentId, tournament.name(), team.name(), team.captainId()));
        return getResponse(tournamentId, team);
    }

    @Transactional
    public RegistrationResponse reject(long organizerId, long tournamentId, long teamId) {
        Tournament tournament = tournamentGuard.lockOwnTournament(tournamentId, organizerId);
        requireBeforeStart(tournament);
        if (!getRegistration(tournamentId, teamId).isActive()) {
            throw new InvalidStateException("Only a pending or approved registration can be rejected");
        }
        TeamSnapshot team = teamApi.getTeam(teamId);
        registrationRepository.review(tournamentId, teamId, RegistrationStatus.REJECTED);
        eventPublisher.publishEvent(new RegistrationRejectedEvent(
                tournamentId, tournament.name(), team.name(), team.captainId()));
        return getResponse(tournamentId, team);
    }

    @Transactional(readOnly = true)
    public List<RegistrationResponse> getRegistrations(long organizerId, long tournamentId) {
        tournamentGuard.getOwnTournament(tournamentId, organizerId);
        List<Registration> registrations = registrationRepository.findByTournamentId(tournamentId);
        Map<Long, String> teamNames = findTeamNames(registrations);
        return registrations.stream()
                .map(registration -> RegistrationResponse.from(registration, teamNames.get(registration.teamId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ParticipantResponse> getParticipants(long tournamentId, Long viewerId) {
        tournamentGuard.getVisibleTournament(tournamentId, viewerId);
        List<Registration> approved = registrationRepository.findByTournamentId(tournamentId).stream()
                .filter(registration -> registration.status() == RegistrationStatus.APPROVED)
                .toList();
        Map<Long, String> teamNames = findTeamNames(approved);
        return approved.stream()
                .map(registration -> new ParticipantResponse(
                        registration.teamId(), teamNames.get(registration.teamId())))
                .sorted(Comparator.comparing(ParticipantResponse::teamName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TeamRegistrationResponse> getTeamRegistrations(long userId, long teamId) {
        if (!teamApi.getTeam(teamId).hasMember(userId)) {
            throw new AccessDeniedException("Only team members can view the registrations of the team");
        }
        List<Registration> registrations = registrationRepository.findByTeamId(teamId);
        List<Long> tournamentIds = registrations.stream().map(Registration::tournamentId).toList();
        Map<Long, Tournament> tournaments = tournamentRepository.findAllByIds(tournamentIds).stream()
                .collect(Collectors.toMap(Tournament::id, tournament -> tournament));
        return registrations.stream()
                .map(registration -> TeamRegistrationResponse.from(
                        registration, tournaments.get(registration.tournamentId())))
                .toList();
    }

    private void requireCaptain(TeamSnapshot team, long userId) {
        if (team.captainId() != userId) {
            throw new AccessDeniedException("Only the team captain can perform this action");
        }
    }

    private void requireBeforeStart(Tournament tournament) {
        tournamentGuard.requireStatus(tournament, TournamentStatus.REGISTRATION_OPEN,
                "Registrations can be changed only before the tournament starts");
    }

    private Registration getRegistration(long tournamentId, long teamId) {
        return registrationRepository.find(tournamentId, teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Registration not found"));
    }

    private RegistrationResponse getResponse(long tournamentId, TeamSnapshot team) {
        return RegistrationResponse.from(getRegistration(tournamentId, team.id()), team.name());
    }

    private int countApproved(long tournamentId) {
        return registrationRepository.countApprovedByTournamentIds(List.of(tournamentId))
                .getOrDefault(tournamentId, 0);
    }

    private Map<Long, String> findTeamNames(List<Registration> registrations) {
        List<Long> teamIds = registrations.stream().map(Registration::teamId).toList();
        return teamApi.getTeams(teamIds).stream()
                .collect(Collectors.toMap(TeamSnapshot::id, TeamSnapshot::name));
    }
}
