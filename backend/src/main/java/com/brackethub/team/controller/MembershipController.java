package com.brackethub.team.controller;

import com.brackethub.security.CurrentUser;
import com.brackethub.team.dto.request.TransferCaptaincyRequest;
import com.brackethub.team.service.MembershipService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/teams/{teamId}")
public class MembershipController {

    private final MembershipService membershipService;

    public MembershipController(MembershipService membershipService) {
        this.membershipService = membershipService;
    }

    @DeleteMapping("/members/{memberId}")
    public ResponseEntity<Void> removeMember(@CurrentUser Long userId,
        @PathVariable long teamId,
        @PathVariable long memberId) {
        membershipService.removeMember(userId, teamId, memberId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    @PostMapping("/leave")
    public ResponseEntity<Void> leaveTeam(@CurrentUser Long userId, @PathVariable long teamId) {
        membershipService.leaveTeam(userId, teamId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    @PutMapping("/captain")
    public ResponseEntity<Void> transferCaptaincy(@CurrentUser Long userId,
        @PathVariable long teamId,
        @Valid @RequestBody TransferCaptaincyRequest request) {
        membershipService.transferCaptaincy(userId, teamId, request.userId());
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}
