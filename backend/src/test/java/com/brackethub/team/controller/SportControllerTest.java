package com.brackethub.team.controller;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.brackethub.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;

class SportControllerTest extends IntegrationTest {

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    void listsSportsWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/sports"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name").value(hasItem("Football")));
    }

    @Test
    void adminCreatesSport() throws Exception {
        String name = unique("Padel");

        createSport(adminToken(), "  " + name + "  ")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value(name));
        mockMvc.perform(get("/api/v1/sports"))
                .andExpect(jsonPath("$[*].name").value(hasItem(name)));
    }

    @Test
    void rejectsDuplicateSportNameIgnoringCase() throws Exception {
        createSport(adminToken(), "football")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("A sport with this name already exists"));
    }

    @Test
    void rejectsBlankSportName() throws Exception {
        createSport(adminToken(), "   ")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists());
    }

    @Test
    void requiresAuthenticationToCreateSport() throws Exception {
        mockMvc.perform(post("/api/v1/sports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Cricket\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void forbidsRegularUsersFromManagingSports() throws Exception {
        String token = registerAndLogin(unique("alice"));

        createSport(token, unique("Cricket")).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/sports/{sportId}", sportIdOf("Football"))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminRenamesSport() throws Exception {
        String token = adminToken();
        long sportId = createSportAndReturnId(token, unique("Squash"));
        String newName = unique("Squash");

        renameSport(token, sportId, newName)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(newName));
    }

    @Test
    void rejectsRenamingToNameOfAnotherSport() throws Exception {
        String token = adminToken();
        long sportId = createSportAndReturnId(token, unique("Rugby"));

        renameSport(token, sportId, "BASKETBALL")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("A sport with this name already exists"));
    }

    @Test
    void returnsNotFoundForUnknownSport() throws Exception {
        renameSport(adminToken(), Long.MAX_VALUE, unique("Golf"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Sport not found"));
    }

    @Test
    void adminDeletesUnusedSport() throws Exception {
        String token = adminToken();
        long sportId = createSportAndReturnId(token, unique("Darts"));

        deleteSport(token, sportId).andExpect(status().isNoContent());

        deleteSport(token, sportId).andExpect(status().isNotFound());
    }

    @Test
    void rejectsDeletingSportUsedByTeam() throws Exception {
        String token = adminToken();
        long sportId = createSportAndReturnId(token, unique("Hockey"));
        jdbcClient.sql("INSERT INTO teams (sport_id, name) VALUES (:sportId, :name)")
                .param("sportId", sportId)
                .param("name", unique("Team"))
                .update();

        deleteSport(token, sportId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("A sport that is used by teams or tournaments cannot be deleted"));
    }

    private long sportIdOf(String name) {
        return jdbcClient.sql("SELECT sport_id FROM sports WHERE name = :name")
                .param("name", name)
                .query(Long.class)
                .single();
    }

    private long createSportAndReturnId(String token, String name) throws Exception {
        String body = createSport(token, name).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private ResultActions createSport(String token, String name) throws Exception {
        return mockMvc.perform(post("/api/v1/sports")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "%s"}
                        """.formatted(name)));
    }

    private ResultActions renameSport(String token, long sportId, String name) throws Exception {
        return mockMvc.perform(put("/api/v1/sports/{sportId}", sportId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "%s"}
                        """.formatted(name)));
    }

    private ResultActions deleteSport(String token, long sportId) throws Exception {
        return mockMvc.perform(delete("/api/v1/sports/{sportId}", sportId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }
}
