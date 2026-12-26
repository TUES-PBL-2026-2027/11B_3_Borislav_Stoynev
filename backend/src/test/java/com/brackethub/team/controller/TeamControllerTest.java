package com.brackethub.team.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.brackethub.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;

class TeamControllerTest extends IntegrationTest {

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    void requiresAuthenticationToCreateTeam() throws Exception {
        mockMvc.perform(post("/api/v1/teams")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createsTeamWithCreatorAsCaptain() throws Exception {
        String username = unique("alice");
        String token = registerAndLogin(username);
        String name = unique("Lions");

        createTeam(token, sportIdOf("Football"), "  " + name + "  ", "  Friday league  ")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value(name))
                .andExpect(jsonPath("$.description").value("Friday league"))
                .andExpect(jsonPath("$.sportName").value("Football"))
                .andExpect(jsonPath("$.captainUsername").value(username))
                .andExpect(jsonPath("$.memberCount").value(1))
                .andExpect(jsonPath("$.archivedAt").value(nullValue()));
    }

    @Test
    void storesBlankDescriptionAsNull() throws Exception {
        String token = registerAndLogin(unique("bob"));

        createTeam(token, sportIdOf("Football"), unique("Tigers"), "   ")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.description").value(nullValue()));
    }

    @Test
    void rejectsInvalidTeamFields() throws Exception {
        String token = registerAndLogin(unique("carol"));

        mockMvc.perform(post("/api/v1/teams")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.sportId").exists())
                .andExpect(jsonPath("$.fieldErrors.name").exists());
    }

    @Test
    void returnsNotFoundForUnknownSport() throws Exception {
        String token = registerAndLogin(unique("dave"));

        createTeam(token, Long.MAX_VALUE, unique("Wolves"), null)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Sport not found"));
    }

    @Test
    void allowsOnlyOneActiveTeamPerSport() throws Exception {
        String token = registerAndLogin(unique("erin"));
        createTeam(token, sportIdOf("Football"), unique("Eagles"), null);

        createTeam(token, sportIdOf("Football"), unique("Hawks"), null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("You are already a member of an active team in this sport"));
        createTeam(token, sportIdOf("Basketball"), unique("Hawks"), null)
                .andExpect(status().isCreated());
    }

    @Test
    void allowsNewTeamInSportAfterOldOneIsArchived() throws Exception {
        String token = registerAndLogin(unique("frank"));
        long teamId = createTeamAndReturnId(token, sportIdOf("Volleyball"), unique("Sharks"));
        archive(teamId);

        createTeam(token, sportIdOf("Volleyball"), unique("Dolphins"), null)
                .andExpect(status().isCreated());
    }

    @Test
    void rejectsDuplicateTeamNameInSameSportIgnoringCase() throws Exception {
        String name = unique("Bears");
        createTeam(registerAndLogin(unique("grace")), sportIdOf("Football"), name, null);
        String token = registerAndLogin(unique("henry"));

        createTeam(token, sportIdOf("Football"), name.toUpperCase(), null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("A team with this name already exists in this sport"));
        createTeam(token, sportIdOf("Handball"), name, null)
                .andExpect(status().isCreated());
    }

    @Test
    void createsOnlyOneTeamWhenTheSameUserSendsTwoRequestsAtOnce() throws Exception {
        String token = registerAndLogin(unique("irene"));
        long sportId = sportIdOf("Tennis");
        CountDownLatch start = new CountDownLatch(1);
        Callable<Integer> request = () -> {
            start.await();
            return createTeam(token, sportId, unique("Racket"), null).andReturn().getResponse().getStatus();
        };
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Future<Integer>> results = List.of(executor.submit(request), executor.submit(request));
            start.countDown();

            assertThat(List.of(results.get(0).get(), results.get(1).get())).containsExactlyInAnyOrder(201, 409);
        } finally {
            executor.shutdown();
        }
    }

    @Test
    void showsTeamAndMembersWithoutAuthentication() throws Exception {
        String username = unique("jack");
        String name = unique("Falcons");
        long teamId = createTeamAndReturnId(registerAndLogin(username), sportIdOf("Football"), name);

        mockMvc.perform(get("/api/v1/teams/{teamId}", teamId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(name))
                .andExpect(jsonPath("$.captainUsername").value(username));
        mockMvc.perform(get("/api/v1/teams/{teamId}/members", teamId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].username").value(username))
                .andExpect(jsonPath("$[0].role").value("CAPTAIN"));
    }

    @Test
    void returnsNotFoundForUnknownTeam() throws Exception {
        mockMvc.perform(get("/api/v1/teams/{teamId}", Long.MAX_VALUE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Team not found"));
    }

    @Test
    void listsOwnTeams() throws Exception {
        String token = registerAndLogin(unique("kate"));
        String footballTeam = unique("Owls");
        String esportsTeam = unique("Bots");
        createTeam(token, sportIdOf("Football"), footballTeam, null);
        createTeam(token, sportIdOf("Esports"), esportsTeam, null);

        mockMvc.perform(get("/api/v1/teams/mine"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/teams/mine").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].name").value(esportsTeam))
                .andExpect(jsonPath("$[0].sportName").value("Esports"))
                .andExpect(jsonPath("$[0].role").value("CAPTAIN"))
                .andExpect(jsonPath("$[1].name").value(footballTeam));
    }

    @Test
    void captainUpdatesTeam() throws Exception {
        String token = registerAndLogin(unique("liam"));
        long teamId = createTeamAndReturnId(token, sportIdOf("Football"), unique("Foxes"));
        String newName = unique("Red Foxes");

        updateTeam(token, teamId, newName, "New description")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(newName))
                .andExpect(jsonPath("$.description").value("New description"));
    }

    @Test
    void forbidsOthersFromUpdatingTeam() throws Exception {
        long teamId = createTeamAndReturnId(registerAndLogin(unique("mia")), sportIdOf("Football"), unique("Cats"));
        String otherToken = registerAndLogin(unique("noah"));

        updateTeam(otherToken, teamId, unique("Stolen"), null)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Only the team captain can perform this action"));
    }

    @Test
    void rejectsUpdatingArchivedTeam() throws Exception {
        String token = registerAndLogin(unique("olivia"));
        long teamId = createTeamAndReturnId(token, sportIdOf("Football"), unique("Bees"));
        archive(teamId);

        updateTeam(token, teamId, unique("Wasps"), null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("An archived team cannot be changed"));
    }

    @Test
    void rejectsRenamingToNameOfAnotherTeamInSameSport() throws Exception {
        String takenName = unique("Rams");
        createTeam(registerAndLogin(unique("paul")), sportIdOf("Football"), takenName, null);
        String token = registerAndLogin(unique("quinn"));
        long teamId = createTeamAndReturnId(token, sportIdOf("Football"), unique("Goats"));

        updateTeam(token, teamId, takenName, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("A team with this name already exists in this sport"));
    }

    private long sportIdOf(String name) {
        return jdbcClient.sql("SELECT sport_id FROM sports WHERE name = :name")
                .param("name", name)
                .query(Long.class)
                .single();
    }

    private void archive(long teamId) {
        jdbcClient.sql("UPDATE teams SET archived_at = CURRENT_TIMESTAMP WHERE team_id = :teamId")
                .param("teamId", teamId)
                .update();
    }

    private long createTeamAndReturnId(String token, long sportId, String name) throws Exception {
        String body = createTeam(token, sportId, name, null).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private ResultActions createTeam(String token, long sportId, String name, String description) throws Exception {
        return mockMvc.perform(post("/api/v1/teams")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(teamJson(sportId, name, description)));
    }

    private ResultActions updateTeam(String token, long teamId, String name, String description) throws Exception {
        return mockMvc.perform(put("/api/v1/teams/{teamId}", teamId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(teamJson(null, name, description)));
    }

    private static String teamJson(Long sportId, String name, String description) {
        String descriptionJson = description == null ? "null" : "\"" + description + "\"";
        return """
                {"sportId": %s, "name": "%s", "description": %s}
                """.formatted(sportId, name, descriptionJson);
    }
}
