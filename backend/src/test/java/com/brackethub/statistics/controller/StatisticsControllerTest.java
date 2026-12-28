package com.brackethub.statistics.controller;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.brackethub.tournament.MatchIntegrationTest;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

class StatisticsControllerTest extends MatchIntegrationTest {

    @Test
    void updatesStandingsAfterEveryResult() throws Exception {
        long tournamentId = startTournament("ROUND_ROBIN", 3);
        getStandings(tournamentId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[*].rank", everyItem(is(1))))
                .andExpect(jsonPath("$[*].played", everyItem(is(0))));

        long matchId = matchIdsOf(tournamentId).getFirst();
        confirmResult(organizerToken, tournamentId, matchId, 0, 2);

        getStandings(tournamentId)
                .andExpect(jsonPath("$[0].teamId").value(teamIdOf(matchId, "team_b_id")))
                .andExpect(jsonPath("$[0].teamName").isNotEmpty())
                .andExpect(jsonPath("$[0].rank").value(1))
                .andExpect(jsonPath("$[0].points").value(3))
                .andExpect(jsonPath("$[1].rank").value(2))
                .andExpect(jsonPath("$[1].played").value(0))
                .andExpect(jsonPath("$[2].teamId").value(teamIdOf(matchId, "team_a_id")))
                .andExpect(jsonPath("$[2].rank").value(3))
                .andExpect(jsonPath("$[2].difference").value(-2));
    }

    @Test
    void showsStandingsOnlyForPublishedRoundRobinTournaments() throws Exception {
        long knockoutId = openTournament(organizerToken, tournamentJson(unique("Cup")));
        long draftId = createTournamentAndReturnId(organizerToken, tournamentJson(unique("Draft")));

        getStandings(knockoutId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Standings are available only for round-robin tournaments"));
        getStandings(draftId)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Tournament not found"));
    }

    @Test
    void summarizesKnockoutTournament() throws Exception {
        long tournamentId = startTournament("SINGLE_ELIMINATION", 4);
        List<Long> matchIds = matchIdsOf(tournamentId);
        confirmResult(organizerToken, tournamentId, matchIds.get(0), 1, 0);

        getSummary(tournamentId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.teamCount").value(4))
                .andExpect(jsonPath("$.totalMatches").value(3))
                .andExpect(jsonPath("$.completedMatches").value(1))
                .andExpect(jsonPath("$.remainingMatches").value(2))
                .andExpect(jsonPath("$.finalPlacements", hasSize(0)));

        confirmResult(organizerToken, tournamentId, matchIds.get(1), 1, 0);
        confirmResult(organizerToken, tournamentId, matchIds.get(2), 0, 1);
        getSummary(tournamentId)
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.remainingMatches").value(0))
                .andExpect(jsonPath("$.finalPlacements", hasSize(2)))
                .andExpect(jsonPath("$.finalPlacements[0].rank").value(1))
                .andExpect(jsonPath("$.finalPlacements[0].teamId").value(teamIdOf(matchIds.get(2), "team_b_id")))
                .andExpect(jsonPath("$.finalPlacements[0].teamName").isNotEmpty())
                .andExpect(jsonPath("$.finalPlacements[1].rank").value(2))
                .andExpect(jsonPath("$.finalPlacements[1].teamId").value(teamIdOf(matchIds.get(2), "team_a_id")));
    }

    @Test
    void summarizesRoundRobinTournamentWithSharedPlaces() throws Exception {
        long tournamentId = startTournament("ROUND_ROBIN", 3);
        for (long matchId : matchIdsOf(tournamentId)) {
            confirmResult(organizerToken, tournamentId, matchId, 1, 1);
        }

        getSummary(tournamentId)
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.finalPlacements", hasSize(3)))
                .andExpect(jsonPath("$.finalPlacements[*].rank", everyItem(is(1))));
    }

    @Test
    void sumsTeamStatisticsOfAllStartedTournaments() throws Exception {
        long firstId = startTournament("SINGLE_ELIMINATION", 4);
        long firstMatchId = matchIdsOf(firstId).getFirst();
        long teamId = teamIdOf(firstMatchId, "team_a_id");
        confirmResult(organizerToken, firstId, firstMatchId, 3, 1);
        long secondId = openTournament(organizerToken,
                tournamentJson(unique("League"), "ROUND_ROBIN", 4, 1, 5, DEADLINE, PLANNED_START.plusDays(1)));
        approve(secondId, teamId);
        review(organizerToken, secondId, submitNewTeam(secondId), "approve");
        review(organizerToken, secondId, submitNewTeam(secondId), "approve");
        passDeadline(secondId);
        start(organizerToken, secondId);
        for (long matchId : matchIdsOf(secondId)) {
            confirmResult(organizerToken, secondId, matchId, 2, 2);
        }

        getTeamStatistics(teamId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.teamId").value(teamId))
                .andExpect(jsonPath("$.teamName").isNotEmpty())
                .andExpect(jsonPath("$.overall.played").value(3))
                .andExpect(jsonPath("$.overall.wins").value(1))
                .andExpect(jsonPath("$.overall.draws").value(2))
                .andExpect(jsonPath("$.overall.losses").value(0))
                .andExpect(jsonPath("$.overall.scored").value(7))
                .andExpect(jsonPath("$.overall.conceded").value(5))
                .andExpect(jsonPath("$.overall.difference").value(2))
                .andExpect(jsonPath("$.tournaments", hasSize(2)))
                .andExpect(jsonPath("$.tournaments[0].tournamentId").value(secondId))
                .andExpect(jsonPath("$.tournaments[0].status").value("COMPLETED"))
                .andExpect(jsonPath("$.tournaments[0].stats.draws").value(2))
                .andExpect(jsonPath("$.tournaments[1].tournamentId").value(firstId))
                .andExpect(jsonPath("$.tournaments[1].status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.tournaments[1].stats.wins").value(1));
        getTeamStatistics(teamIdOf(firstMatchId, "team_b_id"))
                .andExpect(jsonPath("$.overall.losses").value(1))
                .andExpect(jsonPath("$.overall.difference").value(-2));
    }

    @Test
    void ignoresTournamentsThatHaveNotStarted() throws Exception {
        long tournamentId = openTournament(organizerToken, tournamentJson(unique("Cup")));
        long teamId = submitNewTeam(tournamentId);
        review(organizerToken, tournamentId, teamId, "approve");

        getTeamStatistics(teamId)
                .andExpect(jsonPath("$.overall.played").value(0))
                .andExpect(jsonPath("$.tournaments", hasSize(0)));
        getSummary(tournamentId)
                .andExpect(jsonPath("$.teamCount").value(1))
                .andExpect(jsonPath("$.totalMatches").value(0));
    }

    @Test
    void returnsNotFoundForUnknownTeamAndDraftTournament() throws Exception {
        long draftId = createTournamentAndReturnId(organizerToken, tournamentJson(unique("Draft")));

        getSummary(draftId).andExpect(status().isNotFound());
        getTeamStatistics(Long.MAX_VALUE)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Team not found"));
    }

    private void approve(long tournamentId, long teamId) throws Exception {
        submit(captainTokens.get(teamId), tournamentId, teamId);
        review(organizerToken, tournamentId, teamId, "approve").andExpect(status().isOk());
    }

    private ResultActions getSummary(long tournamentId) throws Exception {
        return mockMvc.perform(get("/api/v1/tournaments/{tournamentId}/summary", tournamentId));
    }

    private ResultActions getTeamStatistics(long teamId) throws Exception {
        return mockMvc.perform(get("/api/v1/teams/{teamId}/statistics", teamId));
    }

    private ResultActions getStandings(long tournamentId) throws Exception {
        return mockMvc.perform(get("/api/v1/tournaments/{tournamentId}/standings", tournamentId));
    }
}
