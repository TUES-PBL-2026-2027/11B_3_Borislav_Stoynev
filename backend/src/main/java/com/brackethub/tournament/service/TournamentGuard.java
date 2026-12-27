package com.brackethub.tournament.service;

import com.brackethub.exception.custom.AccessDeniedException;
import com.brackethub.exception.custom.InvalidStateException;
import com.brackethub.exception.custom.ResourceNotFoundException;
import com.brackethub.tournament.api.TournamentStatus;
import com.brackethub.tournament.entity.Tournament;
import com.brackethub.tournament.repository.TournamentRepository;
import org.springframework.stereotype.Component;

@Component
public class TournamentGuard {

    private final TournamentRepository tournamentRepository;

    public TournamentGuard(TournamentRepository tournamentRepository) {
        this.tournamentRepository = tournamentRepository;
    }

    public Tournament getTournament(long tournamentId) {
        return tournamentRepository.findById(tournamentId)
                .orElseThrow(() -> new ResourceNotFoundException("Tournament not found"));
    }

    public Tournament getVisibleTournament(long tournamentId, Long viewerId) {
        Tournament tournament = getTournament(tournamentId);
        requireVisible(tournament, viewerId);
        return tournament;
    }

    public Tournament getOwnTournament(long tournamentId, long organizerId) {
        Tournament tournament = getVisibleTournament(tournamentId, organizerId);
        requireOrganizer(tournament, organizerId);
        return tournament;
    }

    public Tournament lockVisibleTournament(long tournamentId, long viewerId) {
        Tournament tournament = tournamentRepository.lockById(tournamentId)
                .orElseThrow(() -> new ResourceNotFoundException("Tournament not found"));
        requireVisible(tournament, viewerId);
        return tournament;
    }

    public Tournament lockOwnTournament(long tournamentId, long organizerId) {
        Tournament tournament = lockVisibleTournament(tournamentId, organizerId);
        requireOrganizer(tournament, organizerId);
        return tournament;
    }

    public void requireStatus(Tournament tournament, TournamentStatus expected, String message) {
        if (!tournament.hasStatus(expected)) {
            throw new InvalidStateException(message);
        }
    }

    private void requireVisible(Tournament tournament, Long viewerId) {
        if (tournament.hasStatus(TournamentStatus.DRAFT) && !tournament.isOrganizer(viewerId)) {
            throw new ResourceNotFoundException("Tournament not found");
        }
    }

    private void requireOrganizer(Tournament tournament, long userId) {
        if (!tournament.isOrganizer(userId)) {
            throw new AccessDeniedException("Only the organizer of this tournament can perform this action");
        }
    }
}
