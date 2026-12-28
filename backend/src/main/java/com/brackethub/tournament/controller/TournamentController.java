package com.brackethub.tournament.controller;

import com.brackethub.security.CurrentUser;
import com.brackethub.tournament.api.TournamentStatus;
import com.brackethub.tournament.dto.request.TournamentDetailsRequest;
import com.brackethub.tournament.dto.request.TournamentRequest;
import com.brackethub.tournament.dto.response.TournamentResponse;
import com.brackethub.tournament.service.TournamentService;
import com.brackethub.tournament.service.TournamentStartService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tournaments")
public class TournamentController {

    private final TournamentService tournamentService;
    private final TournamentStartService tournamentStartService;

    public TournamentController(TournamentService tournamentService, TournamentStartService tournamentStartService) {
        this.tournamentService = tournamentService;
        this.tournamentStartService = tournamentStartService;
    }

    @GetMapping
    public ResponseEntity<List<TournamentResponse>> listTournaments(@RequestParam(required = false) Long sportId,
        @RequestParam(required = false) TournamentStatus status) {
        return ResponseEntity.status(HttpStatus.OK).body(tournamentService.listPublishedTournaments(sportId, status));
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<List<TournamentResponse>> listMyTournaments(@CurrentUser Long userId) {
        return ResponseEntity.status(HttpStatus.OK).body(tournamentService.listMyTournaments(userId));
    }

    @GetMapping("/{tournamentId}")
    public ResponseEntity<TournamentResponse> getTournament(@CurrentUser(required = false) Long userId,
        @PathVariable long tournamentId) {
        return ResponseEntity.status(HttpStatus.OK).body(tournamentService.getTournament(tournamentId, userId));
    }

    @PostMapping
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<TournamentResponse> createTournament(@CurrentUser Long userId,
        @Valid @RequestBody TournamentRequest request) {
        TournamentResponse response = tournamentService.createTournament(userId, request.toSettings());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("/{tournamentId}")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<TournamentResponse> updateTournament(@CurrentUser Long userId,
        @PathVariable long tournamentId,
        @Valid @RequestBody TournamentRequest request) {
        TournamentResponse response = tournamentService.updateTournament(userId, tournamentId, request.toSettings());
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    @PutMapping("/{tournamentId}/details")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<TournamentResponse> updateDetails(@CurrentUser Long userId,
        @PathVariable long tournamentId,
        @Valid @RequestBody TournamentDetailsRequest request) {
        TournamentResponse response = tournamentService.updateDetails(
                userId, tournamentId, request.description(), request.plannedStartAt());
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    @PostMapping("/{tournamentId}/publish")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<TournamentResponse> publishTournament(@CurrentUser Long userId,
        @PathVariable long tournamentId) {
        return ResponseEntity.status(HttpStatus.OK).body(tournamentService.publishTournament(userId, tournamentId));
    }

    @PostMapping("/{tournamentId}/start")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<TournamentResponse> startTournament(@CurrentUser Long userId,
        @PathVariable long tournamentId) {
        return ResponseEntity.status(HttpStatus.OK).body(tournamentStartService.startTournament(userId, tournamentId));
    }

    @PostMapping("/{tournamentId}/cancel")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<TournamentResponse> cancelTournament(@CurrentUser Long userId,
        @PathVariable long tournamentId) {
        return ResponseEntity.status(HttpStatus.OK).body(tournamentService.cancelTournament(userId, tournamentId));
    }

    @DeleteMapping("/{tournamentId}")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<Void> deleteTournament(@CurrentUser Long userId, @PathVariable long tournamentId) {
        tournamentService.deleteTournament(userId, tournamentId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}
