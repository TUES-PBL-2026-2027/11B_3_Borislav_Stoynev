package com.brackethub.tournament.service;

import com.brackethub.exception.custom.InvalidRequestException;
import com.brackethub.exception.custom.InvalidStateException;
import com.brackethub.exception.custom.ResourceNotFoundException;
import com.brackethub.team.api.TeamApi;
import com.brackethub.team.api.TeamSnapshot;
import com.brackethub.tournament.api.TournamentStatus;
import com.brackethub.tournament.api.event.MatchCompletedEvent;
import com.brackethub.tournament.dto.response.MatchResponse;
import com.brackethub.tournament.entity.Match;
import com.brackethub.tournament.entity.MatchSlot;
import com.brackethub.tournament.entity.MatchStatus;
import com.brackethub.tournament.entity.Tournament;
import com.brackethub.tournament.format.TournamentFormats;
import com.brackethub.tournament.repository.MatchRepository;
import com.brackethub.tournament.repository.TournamentRepository;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MatchService {

    private final MatchRepository matchRepository;
    private final TournamentRepository tournamentRepository;
    private final TournamentGuard tournamentGuard;
    private final TournamentFormats formats;
    private final TeamApi teamApi;
    private final ApplicationEventPublisher eventPublisher;

    public MatchService(MatchRepository matchRepository,
        TournamentRepository tournamentRepository,
        TournamentGuard tournamentGuard,
        TournamentFormats formats,
        TeamApi teamApi,
        ApplicationEventPublisher eventPublisher) {
        this.matchRepository = matchRepository;
        this.tournamentRepository = tournamentRepository;
        this.tournamentGuard = tournamentGuard;
        this.formats = formats;
        this.teamApi = teamApi;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public List<MatchResponse> getMatches(long tournamentId, Long viewerId) {
        tournamentGuard.getVisibleTournament(tournamentId, viewerId);
        return toResponses(matchRepository.findByTournamentId(tournamentId));
    }

    @Transactional
    public MatchResponse scheduleMatch(long organizerId, long tournamentId, long matchId, OffsetDateTime scheduledAt) {
        lockStartedTournament(tournamentId, organizerId);
        if (getMatch(tournamentId, matchId).hasStatus(MatchStatus.COMPLETED)) {
            throw new InvalidStateException("A completed match cannot be rescheduled");
        }
        matchRepository.updateSchedule(matchId, scheduledAt);
        return toResponse(getMatch(tournamentId, matchId));
    }

    @Transactional
    public MatchResponse confirmResult(long organizerId, long tournamentId, long matchId, int scoreA, int scoreB) {
        Tournament tournament = lockStartedTournament(tournamentId, organizerId);
        Match match = getMatch(tournamentId, matchId);
        if (match.hasStatus(MatchStatus.PENDING)) {
            throw new InvalidStateException("Both teams must be known before the result can be entered");
        }
        if (match.hasStatus(MatchStatus.COMPLETED)) {
            throw new InvalidStateException("The result of this match has already been confirmed");
        }
        if (scoreA == scoreB && !formats.of(tournament.format()).allowsDraw()) {
            throw new InvalidRequestException("A knockout match cannot end in a draw");
        }
        matchRepository.complete(matchId, scoreA, scoreB);
        Match completedMatch = getMatch(tournamentId, matchId);
        if (completedMatch.nextMatchId() != null) {
            advanceWinner(completedMatch);
        }
        if (!matchRepository.existsUnfinished(tournamentId)) {
            tournamentRepository.updateStatus(tournamentId, TournamentStatus.COMPLETED);
        }
        publishMatchCompleted(tournament, completedMatch);
        return toResponse(completedMatch);
    }

    private Tournament lockStartedTournament(long tournamentId, long organizerId) {
        Tournament tournament = tournamentGuard.lockOwnTournament(tournamentId, organizerId);
        tournamentGuard.requireStatus(tournament, TournamentStatus.IN_PROGRESS,
                "Matches can be changed only while the tournament is in progress");
        return tournament;
    }

    private Match getMatch(long tournamentId, long matchId) {
        return matchRepository.find(tournamentId, matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match not found"));
    }

    private void advanceWinner(Match match) {
        Match nextMatch = getMatch(match.tournamentId(), match.nextMatchId());
        if (match.nextMatchSlot() == MatchSlot.A) {
            matchRepository.updateTeams(nextMatch.id(), match.winnerTeamId(), nextMatch.teamBId());
        } else {
            matchRepository.updateTeams(nextMatch.id(), nextMatch.teamAId(), match.winnerTeamId());
        }
    }

    private void publishMatchCompleted(Tournament tournament, Match match) {
        TeamSnapshot teamA = teamApi.getTeam(match.teamAId());
        TeamSnapshot teamB = teamApi.getTeam(match.teamBId());
        eventPublisher.publishEvent(new MatchCompletedEvent(
                tournament.id(),
                tournament.name(),
                teamA.name(),
                teamB.name(),
                match.scoreA(),
                match.scoreB(),
                List.of(teamA.captainId(), teamB.captainId())
        ));
    }

    private MatchResponse toResponse(Match match) {
        return toResponses(List.of(match)).getFirst();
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
