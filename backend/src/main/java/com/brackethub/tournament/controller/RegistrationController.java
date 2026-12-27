package com.brackethub.tournament.controller;

import com.brackethub.security.CurrentUser;
import com.brackethub.tournament.dto.request.RegistrationRequest;
import com.brackethub.tournament.dto.response.ParticipantResponse;
import com.brackethub.tournament.dto.response.RegistrationResponse;
import com.brackethub.tournament.service.RegistrationService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tournaments/{tournamentId}")
public class RegistrationController {

    private final RegistrationService registrationService;

    public RegistrationController(RegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @GetMapping("/teams")
    public ResponseEntity<List<ParticipantResponse>> getParticipants(@CurrentUser(required = false) Long userId,
        @PathVariable long tournamentId) {
        return ResponseEntity.status(HttpStatus.OK).body(registrationService.getParticipants(tournamentId, userId));
    }

    @GetMapping("/registrations")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<List<RegistrationResponse>> getRegistrations(@CurrentUser Long userId,
        @PathVariable long tournamentId) {
        return ResponseEntity.status(HttpStatus.OK).body(registrationService.getRegistrations(userId, tournamentId));
    }

    @PostMapping("/registrations")
    public ResponseEntity<RegistrationResponse> submit(@CurrentUser Long userId,
        @PathVariable long tournamentId,
        @Valid @RequestBody RegistrationRequest request) {
        RegistrationResponse response = registrationService.submit(userId, tournamentId, request.teamId());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/registrations/{teamId}/withdraw")
    public ResponseEntity<RegistrationResponse> withdraw(@CurrentUser Long userId,
        @PathVariable long tournamentId,
        @PathVariable long teamId) {
        RegistrationResponse response = registrationService.withdraw(userId, tournamentId, teamId);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    @PostMapping("/registrations/{teamId}/approve")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<RegistrationResponse> approve(@CurrentUser Long userId,
        @PathVariable long tournamentId,
        @PathVariable long teamId) {
        RegistrationResponse response = registrationService.approve(userId, tournamentId, teamId);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    @PostMapping("/registrations/{teamId}/reject")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<RegistrationResponse> reject(@CurrentUser Long userId,
        @PathVariable long tournamentId,
        @PathVariable long teamId) {
        RegistrationResponse response = registrationService.reject(userId, tournamentId, teamId);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }
}
