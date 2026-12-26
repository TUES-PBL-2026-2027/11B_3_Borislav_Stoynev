package com.brackethub.team;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.brackethub.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;

public abstract class TeamIntegrationTest extends IntegrationTest {

    @Autowired
    protected JdbcClient jdbcClient;

    protected long sportIdOf(String name) {
        return jdbcClient.sql("SELECT sport_id FROM sports WHERE name = :name")
                .param("name", name)
                .query(Long.class)
                .single();
    }

    protected void archive(long teamId) {
        jdbcClient.sql("UPDATE teams SET archived_at = CURRENT_TIMESTAMP WHERE team_id = :teamId")
                .param("teamId", teamId)
                .update();
    }

    protected long createTeamAndReturnId(String token, long sportId, String name) throws Exception {
        String body = createTeam(token, sportId, name, null).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    protected ResultActions createTeam(String token, long sportId, String name, String description) throws Exception {
        return mockMvc.perform(post("/api/v1/teams")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(teamJson(sportId, name, description)));
    }

    protected static String teamJson(Long sportId, String name, String description) {
        String descriptionJson = description == null ? "null" : "\"" + description + "\"";
        return """
                {"sportId": %s, "name": "%s", "description": %s}
                """.formatted(sportId, name, descriptionJson);
    }
}
