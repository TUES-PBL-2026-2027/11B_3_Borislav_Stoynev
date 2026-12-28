package com.brackethub.tournament;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.brackethub.team.TeamIntegrationTest;
import com.jayway.jsonpath.JsonPath;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

public abstract class TournamentIntegrationTest extends TeamIntegrationTest {

    protected static final OffsetDateTime DEADLINE =
            OffsetDateTime.now(ZoneOffset.UTC).plusDays(7).withSecond(30).withNano(0);
    protected static final OffsetDateTime PLANNED_START = DEADLINE.plusDays(1);

    protected String registerOrganizerAndLogin(String username) throws Exception {
        long userId = registerAndReturnId(username);
        mockMvc.perform(put("/api/v1/admin/users/{userId}/role", userId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\": \"ORGANIZER\"}"));
        return accessToken(emailOf(username), PASSWORD);
    }

    protected String tournamentJson(String name) {
        return tournamentJson(name, "SINGLE_ELIMINATION", 4, 1, 5, DEADLINE, PLANNED_START);
    }

    protected String tournamentJson(String name, String format, int capacity, int minTeamSize, int maxTeamSize,
        OffsetDateTime registrationDeadline, OffsetDateTime plannedStartAt) {
        return """
                {
                  "sportId": %d,
                  "name": "%s",
                  "description": "Summer edition",
                  "format": "%s",
                  "capacity": %d,
                  "minTeamSize": %d,
                  "maxTeamSize": %d,
                  "registrationDeadline": "%s",
                  "plannedStartAt": "%s"
                }
                """.formatted(sportIdOf("Football"), name, format, capacity, minTeamSize, maxTeamSize,
                registrationDeadline, plannedStartAt);
    }

    protected ResultActions createTournament(String token, String json) throws Exception {
        return mockMvc.perform(post("/api/v1/tournaments")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    protected long createTournamentAndReturnId(String token, String json) throws Exception {
        String body = createTournament(token, json).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    protected ResultActions publish(String token, long tournamentId) throws Exception {
        return mockMvc.perform(post("/api/v1/tournaments/{tournamentId}/publish", tournamentId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    protected long openTournament(String token, String json) throws Exception {
        long tournamentId = createTournamentAndReturnId(token, json);
        publish(token, tournamentId);
        return tournamentId;
    }

    protected ResultActions submit(String token, long tournamentId, long teamId) throws Exception {
        return mockMvc.perform(post("/api/v1/tournaments/{tournamentId}/registrations", tournamentId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"teamId\": " + teamId + "}"));
    }

    protected ResultActions review(String token, long tournamentId, long teamId, String action) throws Exception {
        return mockMvc.perform(post("/api/v1/tournaments/{tournamentId}/registrations/{teamId}/{action}",
                tournamentId, teamId, action)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    protected void passDeadline(long tournamentId) {
        jdbcClient.sql("""
                        UPDATE tournaments SET registration_deadline = CURRENT_TIMESTAMP - INTERVAL '1 hour'
                        WHERE tournament_id = :tournamentId
                        """)
                .param("tournamentId", tournamentId)
                .update();
    }

    protected ResultActions getNotifications(String token) throws Exception {
        return mockMvc.perform(get("/api/v1/notifications").header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    protected ResultActions start(String token, long tournamentId) throws Exception {
        return mockMvc.perform(post("/api/v1/tournaments/{tournamentId}/start", tournamentId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    protected ResultActions getMatches(long tournamentId) throws Exception {
        return mockMvc.perform(get("/api/v1/tournaments/{tournamentId}/matches", tournamentId));
    }

    protected long submitNewTeam(long tournamentId) throws Exception {
        String captainToken = registerAndLogin(unique("captain"));
        long teamId = createTeamAndReturnId(captainToken, sportIdOf("Football"), unique("Team"));
        submit(captainToken, tournamentId, teamId);
        return teamId;
    }
}
