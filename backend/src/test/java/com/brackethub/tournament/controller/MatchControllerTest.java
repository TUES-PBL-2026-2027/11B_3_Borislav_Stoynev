package com.brackethub.tournament.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.brackethub.tournament.TournamentIntegrationTest;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class MatchControllerTest extends TournamentIntegrationTest {

    private final Map<Long, String> captainTokens = new HashMap<>();
    private String organizerToken;

    @BeforeEach
    void createOrganizer() throws Exception {
        organizerToken = registerOrganizerAndLogin(unique("organizer"));
    }

    @Test
    void movesWinnersToTheFinal() throws Exception {
        long tournamentId = startTournament("SINGLE_ELIMINATION", 4);
        List<Long> matchIds = matchIdsOf(tournamentId);
        long firstWinnerId = teamIdOf(matchIds.get(0), "team_a_id");
        long secondWinnerId = teamIdOf(matchIds.get(1), "team_b_id");

        confirmResult(organizerToken, tournamentId, matchIds.get(0), 3, 1)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.scoreA").value(3))
                .andExpect(jsonPath("$.scoreB").value(1))
                .andExpect(jsonPath("$.winnerTeamId").value(firstWinnerId))
                .andExpect(jsonPath("$.confirmedAt").isNotEmpty());
        getMatches(tournamentId)
                .andExpect(jsonPath("$[2].teamAId").value(firstWinnerId))
                .andExpect(jsonPath("$[2].teamBId").value(nullValue()))
                .andExpect(jsonPath("$[2].status").value("PENDING"));

        confirmResult(organizerToken, tournamentId, matchIds.get(1), 0, 2)
                .andExpect(jsonPath("$.winnerTeamId").value(secondWinnerId));
        getMatches(tournamentId)
                .andExpect(jsonPath("$[2].teamAId").value(firstWinnerId))
                .andExpect(jsonPath("$[2].teamBId").value(secondWinnerId))
                .andExpect(jsonPath("$[2].status").value("READY"));
    }

    @Test
    void completesTournamentAfterLastMatch() throws Exception {
        long tournamentId = startTournament("ROUND_ROBIN", 3);
        List<Long> matchIds = matchIdsOf(tournamentId);
        long teamId = teamIdOf(matchIds.get(0), "team_a_id");

        confirmResult(organizerToken, tournamentId, matchIds.get(0), 1, 1)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.winnerTeamId").value(nullValue()));
        confirmResult(organizerToken, tournamentId, matchIds.get(1), 2, 0);
        expectTournamentStatus(tournamentId, "IN_PROGRESS");
        archiveTeam(captainTokens.get(teamId), teamId).andExpect(status().isConflict());

        confirmResult(organizerToken, tournamentId, matchIds.get(2), 0, 1).andExpect(status().isOk());
        expectTournamentStatus(tournamentId, "COMPLETED");
        archiveTeam(captainTokens.get(teamId), teamId).andExpect(status().isOk());
        confirmResult(organizerToken, tournamentId, matchIds.get(2), 5, 0)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Matches can be changed only while the tournament is in progress"));
    }

    @Test
    void rejectsResultsThatAreNotPossible() throws Exception {
        long tournamentId = startTournament("SINGLE_ELIMINATION", 4);
        List<Long> matchIds = matchIdsOf(tournamentId);

        confirmResult(organizerToken, tournamentId, matchIds.get(0), 2, 2)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("A knockout match cannot end in a draw"));
        confirmResult(organizerToken, tournamentId, matchIds.get(0), -1, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.scoreA").exists())
                .andExpect(jsonPath("$.fieldErrors.scoreB").exists());
        confirmResult(organizerToken, tournamentId, matchIds.get(2), 1, 0)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Both teams must be known before the result can be entered"));

        confirmResult(organizerToken, tournamentId, matchIds.get(0), 1, 0).andExpect(status().isOk());
        confirmResult(organizerToken, tournamentId, matchIds.get(0), 0, 1)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("The result of this match has already been confirmed"));
    }

    @Test
    void notifiesCaptainsOfBothTeams() throws Exception {
        long tournamentId = startTournament("ROUND_ROBIN", 3);
        long matchId = matchIdsOf(tournamentId).getFirst();
        long teamAId = teamIdOf(matchId, "team_a_id");
        long teamBId = teamIdOf(matchId, "team_b_id");

        confirmResult(organizerToken, tournamentId, matchId, 2, 1);

        for (Map.Entry<Long, String> captain : captainTokens.entrySet()) {
            boolean played = captain.getKey() == teamAId || captain.getKey() == teamBId;
            getNotifications(captain.getValue())
                    .andExpect(jsonPath("$[0].type").value(played ? "MATCH_COMPLETED" : "TOURNAMENT_STARTED"));
        }
        getNotifications(captainTokens.get(teamAId))
                .andExpect(jsonPath("$[0].message").value(
                        nameOf(tournamentId) + ": " + teamNameOf(teamAId) + " 2 - 1 " + teamNameOf(teamBId)));
    }

    @Test
    void schedulesMatchesThatAreNotCompleted() throws Exception {
        long tournamentId = startTournament("SINGLE_ELIMINATION", 4);
        List<Long> matchIds = matchIdsOf(tournamentId);

        schedule(organizerToken, tournamentId, matchIds.get(2), "\"2027-05-01T18:00:30Z\"")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scheduledAt").value("2027-05-01T18:00:30Z"))
                .andExpect(jsonPath("$.status").value("PENDING"));
        schedule(organizerToken, tournamentId, matchIds.get(2), "null")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scheduledAt").value(nullValue()));

        confirmResult(organizerToken, tournamentId, matchIds.get(0), 1, 0);
        schedule(organizerToken, tournamentId, matchIds.get(0), "\"2027-05-01T18:00:30Z\"")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("A completed match cannot be rescheduled"));
    }

    @Test
    void allowsOnlyOwnOrganizerToManageMatches() throws Exception {
        long tournamentId = startTournament("ROUND_ROBIN", 3);
        long matchId = matchIdsOf(tournamentId).getFirst();
        String captainToken = captainTokens.values().iterator().next();
        String otherOrganizerToken = registerOrganizerAndLogin(unique("organizer"));
        long otherTournamentId = openTournament(otherOrganizerToken, tournamentJson(unique("Cup")));

        mockMvc.perform(post("/api/v1/tournaments/{tournamentId}/matches/{matchId}/result", tournamentId, matchId))
                .andExpect(status().isUnauthorized());
        confirmResult(captainToken, tournamentId, matchId, 1, 0).andExpect(status().isForbidden());
        confirmResult(otherOrganizerToken, tournamentId, matchId, 1, 0).andExpect(status().isForbidden());
        schedule(otherOrganizerToken, tournamentId, matchId, "null").andExpect(status().isForbidden());
        confirmResult(otherOrganizerToken, otherTournamentId, matchId, 1, 0).andExpect(status().isConflict());
    }

    @Test
    void findsMatchOnlyInItsOwnTournament() throws Exception {
        long tournamentId = startTournament("ROUND_ROBIN", 3);
        long matchOfOtherTournament = matchIdsOf(startTournament("ROUND_ROBIN", 3)).getFirst();

        confirmResult(organizerToken, tournamentId, matchOfOtherTournament, 1, 0)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Match not found"));
    }

    @Test
    void keepsBothFinalistsWhenSemifinalsAreConfirmedAtOnce() throws Exception {
        long tournamentId = startTournament("SINGLE_ELIMINATION", 4);
        List<Long> matchIds = matchIdsOf(tournamentId);

        List<Integer> statuses = runWhileLocked(
                () -> lockMatch(matchIds.get(2)),
                () -> confirmResult(organizerToken, tournamentId, matchIds.get(0), 1, 0)
                        .andReturn().getResponse().getStatus(),
                () -> confirmResult(organizerToken, tournamentId, matchIds.get(1), 1, 0)
                        .andReturn().getResponse().getStatus());

        assertThat(statuses).containsExactly(200, 200);
        getMatches(tournamentId)
                .andExpect(jsonPath("$[2].teamAId").value(teamIdOf(matchIds.get(0), "team_a_id")))
                .andExpect(jsonPath("$[2].teamBId").value(teamIdOf(matchIds.get(1), "team_a_id")))
                .andExpect(jsonPath("$[2].status").value("READY"));
    }

    private long startTournament(String format, int teamCount) throws Exception {
        long tournamentId = openTournament(organizerToken,
                tournamentJson(unique("Cup"), format, 4, 1, 5, DEADLINE, PLANNED_START));
        for (int i = 0; i < teamCount; i++) {
            String captainToken = registerAndLogin(unique("captain"));
            long teamId = createTeamAndReturnId(captainToken, sportIdOf("Football"), unique("Team"));
            submit(captainToken, tournamentId, teamId);
            review(organizerToken, tournamentId, teamId, "approve").andExpect(status().isOk());
            captainTokens.put(teamId, captainToken);
        }
        passDeadline(tournamentId);
        start(organizerToken, tournamentId).andExpect(status().isOk());
        return tournamentId;
    }

    private List<Long> matchIdsOf(long tournamentId) {
        return jdbcClient.sql("""
                        SELECT match_id FROM matches WHERE tournament_id = :tournamentId
                        ORDER BY round_number, match_number
                        """)
                .param("tournamentId", tournamentId)
                .query(Long.class)
                .list();
    }

    private long teamIdOf(long matchId, String column) {
        return jdbcClient.sql("SELECT " + column + " FROM matches WHERE match_id = :matchId")
                .param("matchId", matchId)
                .query(Long.class)
                .single();
    }

    private String teamNameOf(long teamId) {
        return jdbcClient.sql("SELECT name FROM teams WHERE team_id = :teamId")
                .param("teamId", teamId)
                .query(String.class)
                .single();
    }

    private String nameOf(long tournamentId) {
        return jdbcClient.sql("SELECT name FROM tournaments WHERE tournament_id = :tournamentId")
                .param("tournamentId", tournamentId)
                .query(String.class)
                .single();
    }

    private void lockMatch(long matchId) {
        jdbcClient.sql("SELECT match_id FROM matches WHERE match_id = :matchId FOR UPDATE")
                .param("matchId", matchId)
                .query(Long.class)
                .single();
    }

    private void expectTournamentStatus(long tournamentId, String expected) throws Exception {
        mockMvc.perform(get("/api/v1/tournaments/{tournamentId}", tournamentId))
                .andExpect(jsonPath("$.status").value(expected));
    }

    private ResultActions confirmResult(String token, long tournamentId, long matchId, Integer scoreA, Integer scoreB)
            throws Exception {
        return mockMvc.perform(
                post("/api/v1/tournaments/{tournamentId}/matches/{matchId}/result", tournamentId, matchId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scoreA\": " + scoreA + ", \"scoreB\": " + scoreB + "}"));
    }

    private ResultActions schedule(String token, long tournamentId, long matchId, String scheduledAtJson)
            throws Exception {
        return mockMvc.perform(
                put("/api/v1/tournaments/{tournamentId}/matches/{matchId}/schedule", tournamentId, matchId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scheduledAt\": " + scheduledAtJson + "}"));
    }
}
