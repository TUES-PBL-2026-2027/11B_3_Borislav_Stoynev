package com.brackethub.team.controller;

import com.brackethub.security.CurrentUser;
import com.brackethub.team.dto.request.CreateInvitationRequest;
import com.brackethub.team.dto.response.InvitationResponse;
import com.brackethub.team.service.InvitationService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/teams/{teamId}/invitations")
public class TeamInvitationController {

    private final InvitationService invitationService;

    public TeamInvitationController(InvitationService invitationService) {
        this.invitationService = invitationService;
    }

    @PostMapping
    public ResponseEntity<InvitationResponse> invite(@CurrentUser Long userId,
        @PathVariable long teamId,
        @Valid @RequestBody CreateInvitationRequest request) {
        InvitationResponse response = invitationService.invite(userId, teamId, request.username());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<List<InvitationResponse>> getTeamInvitations(@CurrentUser Long userId,
        @PathVariable long teamId) {
        return ResponseEntity.status(HttpStatus.OK).body(invitationService.getTeamInvitations(userId, teamId));
    }
}
