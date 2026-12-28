package com.brackethub.tournament.service;

import com.brackethub.tournament.api.MatchSnapshot;
import com.brackethub.tournament.api.TournamentApi;
import com.brackethub.tournament.api.TournamentSnapshot;
import com.brackethub.tournament.entity.Match;
import com.brackethub.tournament.entity.MatchStatus;
import com.brackethub.tournament.entity.Registration;
import com.brackethub.tournament.entity.RegistrationStatus;
import com.brackethub.tournament.entity.Tournament;
import com.brackethub.tournament.repository.MatchRepository;
import com.brackethub.tournament.repository.RegistrationRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TournamentApiService implements TournamentApi {

    private final RegistrationRepository registrationRepository;
    private final MatchRepository matchRepository;
    private final TournamentGuard tournamentGuard;

    public TournamentApiService(RegistrationRepository registrationRepository,
        MatchRepository matchRepository,
        TournamentGuard tournamentGuard) {
        this.registrationRepository = registrationRepository;
        this.matchRepository = matchRepository;
        this.tournamentGuard = tournamentGuard;
    }

    @Override
    @Transactional(readOnly = true)
    public TournamentSnapshot getPublishedTournament(long tournamentId) {
        Tournament tournament = tournamentGuard.getVisibleTournament(tournamentId, null);
        return new TournamentSnapshot(tournament.id(), tournament.name(), tournament.format(), tournament.status());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Long> findApprovedTeamIds(long tournamentId) {
        return registrationRepository.findByTournamentId(tournamentId).stream()
                .filter(registration -> registration.status() == RegistrationStatus.APPROVED)
                .map(Registration::teamId)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<MatchSnapshot> findMatches(long tournamentId) {
        return matchRepository.findByTournamentId(tournamentId).stream()
                .map(this::toSnapshot)
                .toList();
    }

    private MatchSnapshot toSnapshot(Match match) {
        return new MatchSnapshot(
                match.teamAId(),
                match.teamBId(),
                match.scoreA(),
                match.scoreB(),
                match.hasStatus(MatchStatus.COMPLETED)
        );
    }
}
