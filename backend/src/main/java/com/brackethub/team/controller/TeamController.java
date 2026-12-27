package com.brackethub.team.controller;

import com.brackethub.security.CurrentUser;
import com.brackethub.team.dto.request.CreateTeamRequest;
import com.brackethub.team.dto.request.UpdateTeamRequest;
import com.brackethub.team.dto.response.MemberResponse;
import com.brackethub.team.dto.response.MyTeamResponse;
import com.brackethub.team.dto.response.TeamResponse;
import com.brackethub.team.service.TeamService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/teams")
public class TeamController {

    private final TeamService teamService;

    public TeamController(TeamService teamService) {
        this.teamService = teamService;
    }

    @PostMapping
    public ResponseEntity<TeamResponse> createTeam(@CurrentUser Long userId,
        @Valid @RequestBody CreateTeamRequest request) {
        TeamResponse response = teamService.createTeam(
                userId, request.sportId(), request.name(), request.description());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/mine")
    public ResponseEntity<List<MyTeamResponse>> getMyTeams(@CurrentUser Long userId) {
        return ResponseEntity.status(HttpStatus.OK).body(teamService.getMyTeams(userId));
    }

    @GetMapping("/{teamId}")
    public ResponseEntity<TeamResponse> getTeam(@PathVariable long teamId) {
        return ResponseEntity.status(HttpStatus.OK).body(teamService.getTeam(teamId));
    }

    @GetMapping("/{teamId}/members")
    public ResponseEntity<List<MemberResponse>> getMembers(@PathVariable long teamId) {
        return ResponseEntity.status(HttpStatus.OK).body(teamService.getMembers(teamId));
    }

    @PutMapping("/{teamId}")
    public ResponseEntity<TeamResponse> updateTeam(@CurrentUser Long userId,
        @PathVariable long teamId,
        @Valid @RequestBody UpdateTeamRequest request) {
        TeamResponse response = teamService.updateTeam(userId, teamId, request.name(), request.description());
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    @PostMapping("/{teamId}/archive")
    public ResponseEntity<TeamResponse> archiveTeam(@CurrentUser Long userId, @PathVariable long teamId) {
        return ResponseEntity.status(HttpStatus.OK).body(teamService.archiveTeam(userId, teamId));
    }

    @DeleteMapping("/{teamId}")
    public ResponseEntity<Void> deleteTeam(@CurrentUser Long userId, @PathVariable long teamId) {
        teamService.deleteTeam(userId, teamId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}
