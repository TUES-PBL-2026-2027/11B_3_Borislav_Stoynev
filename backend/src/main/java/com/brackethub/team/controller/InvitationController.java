package com.brackethub.team.controller;

import com.brackethub.security.CurrentUser;
import com.brackethub.team.dto.response.InvitationResponse;
import com.brackethub.team.service.InvitationService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/invitations")
public class InvitationController {

    private final InvitationService invitationService;

    public InvitationController(InvitationService invitationService) {
        this.invitationService = invitationService;
    }

    @GetMapping
    public ResponseEntity<List<InvitationResponse>> getMyInvitations(@CurrentUser Long userId) {
        return ResponseEntity.status(HttpStatus.OK).body(invitationService.getMyInvitations(userId));
    }

    @PostMapping("/{invitationId}/accept")
    public ResponseEntity<Void> accept(@CurrentUser Long userId, @PathVariable long invitationId) {
        invitationService.accept(userId, invitationId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    @PostMapping("/{invitationId}/reject")
    public ResponseEntity<Void> reject(@CurrentUser Long userId, @PathVariable long invitationId) {
        invitationService.reject(userId, invitationId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}
