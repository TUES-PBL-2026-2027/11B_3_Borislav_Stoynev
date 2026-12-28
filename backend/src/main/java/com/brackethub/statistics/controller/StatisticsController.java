package com.brackethub.statistics.controller;

import com.brackethub.statistics.dto.response.StandingResponse;
import com.brackethub.statistics.dto.response.TeamStatisticsResponse;
import com.brackethub.statistics.dto.response.TournamentSummaryResponse;
import com.brackethub.statistics.service.StatisticsService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class StatisticsController {

    private final StatisticsService statisticsService;

    public StatisticsController(StatisticsService statisticsService) {
        this.statisticsService = statisticsService;
    }

    @GetMapping("/tournaments/{tournamentId}/standings")
    public ResponseEntity<List<StandingResponse>> getStandings(@PathVariable long tournamentId) {
        return ResponseEntity.status(HttpStatus.OK).body(statisticsService.getStandings(tournamentId));
    }

    @GetMapping("/tournaments/{tournamentId}/summary")
    public ResponseEntity<TournamentSummaryResponse> getSummary(@PathVariable long tournamentId) {
        return ResponseEntity.status(HttpStatus.OK).body(statisticsService.getSummary(tournamentId));
    }

    @GetMapping("/teams/{teamId}/statistics")
    public ResponseEntity<TeamStatisticsResponse> getTeamStatistics(@PathVariable long teamId) {
        return ResponseEntity.status(HttpStatus.OK).body(statisticsService.getTeamStatistics(teamId));
    }
}
