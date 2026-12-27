package com.brackethub.team;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.brackethub.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

public abstract class TeamIntegrationTest extends IntegrationTest {

    @Autowired
    protected JdbcClient jdbcClient;

    @Autowired
    protected TransactionTemplate transactionTemplate;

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

    protected ResultActions archiveTeam(String token, long teamId) throws Exception {
        return mockMvc.perform(post("/api/v1/teams/{teamId}/archive", teamId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    protected ResultActions deleteTeam(String token, long teamId) throws Exception {
        return mockMvc.perform(delete("/api/v1/teams/{teamId}", teamId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    protected static String teamJson(Long sportId, String name, String description) {
        String descriptionJson = description == null ? "null" : "\"" + description + "\"";
        return """
                {"sportId": %s, "name": "%s", "description": %s}
                """.formatted(sportId, name, descriptionJson);
    }

    protected long inviteAndReturnId(String token, long teamId, String username) throws Exception {
        String body = invite(token, teamId, username).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    protected long memberCountOf(long teamId) {
        return jdbcClient.sql("SELECT COUNT(*) FROM team_members WHERE team_id = :teamId")
                .param("teamId", teamId)
                .query(Long.class)
                .single();
    }

    protected ResultActions invite(String token, long teamId, String username) throws Exception {
        return mockMvc.perform(post("/api/v1/teams/{teamId}/invitations", teamId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\": \"" + username + "\"}"));
    }

    protected ResultActions accept(String token, long invitationId) throws Exception {
        return mockMvc.perform(post("/api/v1/invitations/{invitationId}/accept", invitationId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    protected void addMember(String captainToken, long teamId, String username, String token) throws Exception {
        accept(token, inviteAndReturnId(captainToken, teamId, username));
    }

    protected List<Integer> runWhileLocked(Runnable lock, Callable<Integer> first, Callable<Integer> second)
            throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Future<Integer>> results = transactionTemplate.execute(transaction -> {
                lock.run();
                List<Future<Integer>> submitted = List.of(executor.submit(first), executor.submit(second));
                jdbcClient.sql("SELECT pg_sleep(0.5)").query().listOfRows();
                return submitted;
            });
            return List.of(results.get(0).get(), results.get(1).get());
        } finally {
            executor.shutdown();
        }
    }
}
