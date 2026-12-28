package com.brackethub.statistics.controller;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.brackethub.tournament.MatchIntegrationTest;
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

    private ResultActions getStandings(long tournamentId) throws Exception {
        return mockMvc.perform(get("/api/v1/tournaments/{tournamentId}/standings", tournamentId));
    }
}
