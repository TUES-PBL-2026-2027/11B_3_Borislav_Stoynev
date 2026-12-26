package com.brackethub.team.controller;

import com.brackethub.team.dto.request.SportRequest;
import com.brackethub.team.dto.response.SportResponse;
import com.brackethub.team.entity.Sport;
import com.brackethub.team.service.SportService;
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
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/sports")
public class SportController {

    private final SportService sportService;

    public SportController(SportService sportService) {
        this.sportService = sportService;
    }

    @GetMapping
    public ResponseEntity<List<SportResponse>> listSports() {
        List<SportResponse> response = sportService.listSports().stream()
                .map(SportResponse::from)
                .toList();
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SportResponse> createSport(@Valid @RequestBody SportRequest request) {
        Sport sport = sportService.createSport(request.name());
        return ResponseEntity.status(HttpStatus.CREATED).body(SportResponse.from(sport));
    }

    @PutMapping("/{sportId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SportResponse> renameSport(@PathVariable long sportId,
        @Valid @RequestBody SportRequest request) {
        Sport sport = sportService.renameSport(sportId, request.name());
        return ResponseEntity.status(HttpStatus.OK).body(SportResponse.from(sport));
    }

    @DeleteMapping("/{sportId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteSport(@PathVariable long sportId) {
        sportService.deleteSport(sportId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}
