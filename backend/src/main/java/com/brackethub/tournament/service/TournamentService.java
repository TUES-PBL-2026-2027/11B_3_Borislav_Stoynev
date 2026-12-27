package com.brackethub.tournament.service;

import com.brackethub.exception.custom.InvalidRequestException;
import com.brackethub.exception.custom.InvalidStateException;
import com.brackethub.exception.custom.ResourceNotFoundException;
import com.brackethub.team.api.TeamApi;
import com.brackethub.team.api.TeamSnapshot;
import com.brackethub.tournament.api.TournamentStatus;
import com.brackethub.tournament.api.event.TournamentCancelledEvent;
import com.brackethub.tournament.dto.response.TournamentResponse;
import com.brackethub.tournament.entity.Registration;
import com.brackethub.tournament.entity.Tournament;
import com.brackethub.tournament.entity.TournamentSettings;
import com.brackethub.tournament.format.TournamentFormatStrategy;
import com.brackethub.tournament.format.TournamentFormats;
import com.brackethub.tournament.repository.RegistrationRepository;
import com.brackethub.tournament.repository.TournamentRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TournamentService {

    private final TournamentRepository tournamentRepository;
    private final RegistrationRepository registrationRepository;
    private final TournamentGuard tournamentGuard;
    private final TournamentResponseAssembler responseAssembler;
    private final TournamentFormats formats;
    private final TeamApi teamApi;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    public TournamentService(TournamentRepository tournamentRepository,
        RegistrationRepository registrationRepository,
        TournamentGuard tournamentGuard,
        TournamentResponseAssembler responseAssembler,
        TournamentFormats formats,
        TeamApi teamApi,
        ApplicationEventPublisher eventPublisher,
        Clock clock) {
        this.tournamentRepository = tournamentRepository;
        this.registrationRepository = registrationRepository;
        this.tournamentGuard = tournamentGuard;
        this.responseAssembler = responseAssembler;
        this.formats = formats;
        this.teamApi = teamApi;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    @Transactional
    public TournamentResponse createTournament(long organizerId, TournamentSettings settings) {
        validateSettings(settings);
        long tournamentId = tournamentRepository.insert(organizerId, settings);
        return getResponse(tournamentId);
    }

    @Transactional(readOnly = true)
    public TournamentResponse getTournament(long tournamentId, Long viewerId) {
        return responseAssembler.toResponse(tournamentGuard.getVisibleTournament(tournamentId, viewerId));
    }

    @Transactional(readOnly = true)
    public List<TournamentResponse> listPublishedTournaments(Long sportId, TournamentStatus status) {
        return responseAssembler.toResponses(tournamentRepository.findPublished(sportId, status));
    }

    @Transactional(readOnly = true)
    public List<TournamentResponse> listMyTournaments(long organizerId) {
        return responseAssembler.toResponses(tournamentRepository.findByOrganizerId(organizerId));
    }

    @Transactional
    public TournamentResponse updateTournament(long organizerId, long tournamentId, TournamentSettings settings) {
        Tournament tournament = tournamentGuard.lockOwnTournament(tournamentId, organizerId);
        tournamentGuard.requireStatus(tournament, TournamentStatus.DRAFT,
                "All settings can be changed only while the tournament is a draft");
        validateSettings(settings);
        tournamentRepository.update(tournamentId, settings);
        return getResponse(tournamentId);
    }

    @Transactional
    public TournamentResponse updateDetails(long organizerId, long tournamentId,
        String description, OffsetDateTime plannedStartAt) {
        Tournament tournament = tournamentGuard.lockOwnTournament(tournamentId, organizerId);
        tournamentGuard.requireStatus(tournament, TournamentStatus.REGISTRATION_OPEN,
                "The details can be changed only while the tournament is open for registration");
        validateDates(tournament.registrationDeadline(), plannedStartAt);
        tournamentRepository.updateDetails(tournamentId, description, plannedStartAt);
        return getResponse(tournamentId);
    }

    @Transactional
    public TournamentResponse publishTournament(long organizerId, long tournamentId) {
        Tournament tournament = tournamentGuard.lockOwnTournament(tournamentId, organizerId);
        tournamentGuard.requireStatus(tournament, TournamentStatus.DRAFT,
                "Only a draft tournament can be published");
        if (tournament.isDeadlinePassed(OffsetDateTime.now(clock))) {
            throw new InvalidStateException("The registration deadline must be in the future");
        }
        tournamentRepository.updateStatus(tournamentId, TournamentStatus.REGISTRATION_OPEN);
        return getResponse(tournamentId);
    }

    @Transactional
    public TournamentResponse cancelTournament(long organizerId, long tournamentId) {
        Tournament tournament = tournamentGuard.lockOwnTournament(tournamentId, organizerId);
        tournamentGuard.requireStatus(tournament, TournamentStatus.REGISTRATION_OPEN,
                "Only a tournament that is open for registration can be cancelled");
        tournamentRepository.updateStatus(tournamentId, TournamentStatus.CANCELLED);
        eventPublisher.publishEvent(new TournamentCancelledEvent(
                tournamentId, tournament.name(), findCaptainIds(tournamentId)));
        return getResponse(tournamentId);
    }

    @Transactional
    public void deleteTournament(long organizerId, long tournamentId) {
        Tournament tournament = tournamentGuard.lockOwnTournament(tournamentId, organizerId);
        tournamentGuard.requireStatus(tournament, TournamentStatus.DRAFT,
                "Only a draft tournament can be deleted");
        tournamentRepository.delete(tournamentId);
    }

    private TournamentResponse getResponse(long tournamentId) {
        return responseAssembler.toResponse(tournamentGuard.getTournament(tournamentId));
    }

    private List<Long> findCaptainIds(long tournamentId) {
        List<Long> teamIds = registrationRepository.findByTournamentId(tournamentId).stream()
                .filter(Registration::isActive)
                .map(Registration::teamId)
                .toList();
        return teamApi.getTeams(teamIds).stream()
                .map(TeamSnapshot::captainId)
                .toList();
    }

    private void validateSettings(TournamentSettings settings) {
        if (!teamApi.existsSport(settings.sportId())) {
            throw new ResourceNotFoundException("Sport not found");
        }
        TournamentFormatStrategy strategy = formats.of(settings.format());
        if (!strategy.isValidTeamCount(settings.capacity())) {
            throw new InvalidRequestException("The capacity for this format must be " + strategy.teamCountRule());
        }
        if (settings.maxTeamSize() < settings.minTeamSize()) {
            throw new InvalidRequestException("The maximum team size cannot be smaller than the minimum team size");
        }
        validateDates(settings.registrationDeadline(), settings.plannedStartAt());
    }

    private void validateDates(OffsetDateTime registrationDeadline, OffsetDateTime plannedStartAt) {
        if (plannedStartAt.isBefore(registrationDeadline)) {
            throw new InvalidRequestException("The planned start cannot be before the registration deadline");
        }
    }
}
