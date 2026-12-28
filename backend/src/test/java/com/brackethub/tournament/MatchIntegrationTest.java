package com.brackethub.tournament;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

public abstract class MatchIntegrationTest extends TournamentIntegrationTest {

    protected final Map<Long, String> captainTokens = new HashMap<>();
    protected String organizerToken;

    @BeforeEach
    void createOrganizer() throws Exception {
        organizerToken = registerOrganizerAndLogin(unique("organizer"));
    }

    protected long startTournament(String format, int teamCount) throws Exception {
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

    protected List<Long> matchIdsOf(long tournamentId) {
        return jdbcClient.sql("""
                        SELECT match_id FROM matches WHERE tournament_id = :tournamentId
                        ORDER BY round_number, match_number
                        """)
                .param("tournamentId", tournamentId)
                .query(Long.class)
                .list();
    }

    protected long teamIdOf(long matchId, String column) {
        return jdbcClient.sql("SELECT " + column + " FROM matches WHERE match_id = :matchId")
                .param("matchId", matchId)
                .query(Long.class)
                .single();
    }

    protected ResultActions confirmResult(String token, long tournamentId, long matchId, Integer scoreA, Integer scoreB)
            throws Exception {
        return mockMvc.perform(
                post("/api/v1/tournaments/{tournamentId}/matches/{matchId}/result", tournamentId, matchId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scoreA\": " + scoreA + ", \"scoreB\": " + scoreB + "}"));
    }
}
