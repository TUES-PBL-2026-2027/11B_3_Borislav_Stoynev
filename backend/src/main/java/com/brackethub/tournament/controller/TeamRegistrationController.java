package com.brackethub.tournament.controller;

import com.brackethub.security.CurrentUser;
import com.brackethub.tournament.dto.response.TeamRegistrationResponse;
import com.brackethub.tournament.service.RegistrationService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/teams/{teamId}/registrations")
public class TeamRegistrationController {

    private final RegistrationService registrationService;

    public TeamRegistrationController(RegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @GetMapping
    public ResponseEntity<List<TeamRegistrationResponse>> getTeamRegistrations(@CurrentUser Long userId,
        @PathVariable long teamId) {
        return ResponseEntity.status(HttpStatus.OK).body(registrationService.getTeamRegistrations(userId, teamId));
    }
}
