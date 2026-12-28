package com.brackethub.tournament.controller;

import com.brackethub.security.CurrentUser;
import com.brackethub.tournament.dto.request.MatchResultRequest;
import com.brackethub.tournament.dto.request.MatchScheduleRequest;
import com.brackethub.tournament.dto.response.MatchResponse;
import com.brackethub.tournament.service.MatchService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tournaments/{tournamentId}/matches")
public class MatchController {

    private final MatchService matchService;

    public MatchController(MatchService matchService) {
        this.matchService = matchService;
    }

    @GetMapping
    public ResponseEntity<List<MatchResponse>> getMatches(@CurrentUser(required = false) Long userId,
        @PathVariable long tournamentId) {
        return ResponseEntity.status(HttpStatus.OK).body(matchService.getMatches(tournamentId, userId));
    }

    @PutMapping("/{matchId}/schedule")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<MatchResponse> scheduleMatch(@CurrentUser Long userId,
        @PathVariable long tournamentId,
        @PathVariable long matchId,
        @RequestBody MatchScheduleRequest request) {
        MatchResponse response = matchService.scheduleMatch(userId, tournamentId, matchId, request.scheduledAt());
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    @PostMapping("/{matchId}/result")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<MatchResponse> confirmResult(@CurrentUser Long userId,
        @PathVariable long tournamentId,
        @PathVariable long matchId,
        @Valid @RequestBody MatchResultRequest request) {
        MatchResponse response = matchService.confirmResult(
                userId, tournamentId, matchId, request.scoreA(), request.scoreB());
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }
}
