package com.brackethub.tournament.controller;

import com.brackethub.security.CurrentUser;
import com.brackethub.tournament.dto.response.MatchResponse;
import com.brackethub.tournament.service.MatchService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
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
}
