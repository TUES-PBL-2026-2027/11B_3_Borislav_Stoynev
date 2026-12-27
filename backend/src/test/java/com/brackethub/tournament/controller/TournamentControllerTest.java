package com.brackethub.tournament.controller;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.brackethub.tournament.TournamentIntegrationTest;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class TournamentControllerTest extends TournamentIntegrationTest {

    @Test
    void allowsOnlyOrganizersToCreateTournaments() throws Exception {
        String json = tournamentJson(unique("Cup"));

        mockMvc.perform(post("/api/v1/tournaments").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isUnauthorized());
        createTournament(registerAndLogin(unique("alice")), json).andExpect(status().isForbidden());
        createTournament(adminToken(), json).andExpect(status().isForbidden());
    }

    @Test
    void createsTournamentAsDraft() throws Exception {
        String organizer = unique("bob");
        String token = registerOrganizerAndLogin(organizer);
        String name = unique("Cup");

        createTournament(token, tournamentJson("  " + name + "  "))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value(name))
                .andExpect(jsonPath("$.description").value("Summer edition"))
                .andExpect(jsonPath("$.sportName").value("Football"))
                .andExpect(jsonPath("$.format").value("SINGLE_ELIMINATION"))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.capacity").value(4))
                .andExpect(jsonPath("$.approvedTeamCount").value(0))
                .andExpect(jsonPath("$.registrationDeadline").value(DEADLINE.toString()))
                .andExpect(jsonPath("$.organizerUsername").value(organizer));
    }

    @Test
    void rejectsMissingFields() throws Exception {
        createTournament(registerOrganizerAndLogin(unique("carol")), "{\"name\": \" \", \"minTeamSize\": 0}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.sportId").exists())
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.format").exists())
                .andExpect(jsonPath("$.fieldErrors.capacity").exists())
                .andExpect(jsonPath("$.fieldErrors.minTeamSize").exists())
                .andExpect(jsonPath("$.fieldErrors.maxTeamSize").exists())
                .andExpect(jsonPath("$.fieldErrors.registrationDeadline").exists())
                .andExpect(jsonPath("$.fieldErrors.plannedStartAt").exists());
    }

    @ParameterizedTest
    @CsvSource({
            "SINGLE_ELIMINATION, 4, 201",
            "SINGLE_ELIMINATION, 16, 201",
            "SINGLE_ELIMINATION, 6, 400",
            "SINGLE_ELIMINATION, 32, 400",
            "ROUND_ROBIN, 3, 201",
            "ROUND_ROBIN, 8, 201",
            "ROUND_ROBIN, 2, 400",
            "ROUND_ROBIN, 9, 400"
    })
    void checksCapacityByFormat(String format, int capacity, int expectedStatus) throws Exception {
        String token = registerOrganizerAndLogin(unique("dave"));

        createTournament(token, tournamentJson(unique("Cup"), format, capacity, 1, 5, DEADLINE, PLANNED_START))
                .andExpect(status().is(expectedStatus));
    }

    @Test
    void rejectsInconsistentSettings() throws Exception {
        String token = registerOrganizerAndLogin(unique("erin"));
        String name = unique("Cup");

        createTournament(token, tournamentJson(name, "ROUND_ROBIN", 4, 5, 3, DEADLINE, PLANNED_START))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("The maximum team size cannot be smaller than the minimum team size"));
        createTournament(token, tournamentJson(name, "ROUND_ROBIN", 4, 1, 5, DEADLINE, DEADLINE.minusDays(1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("The planned start cannot be before the registration deadline"));
        createTournament(token, tournamentJson(name)
                .replace("\"sportId\": " + sportIdOf("Football"), "\"sportId\": " + Long.MAX_VALUE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Sport not found"));
    }

    @Test
    void showsDraftOnlyToItsOrganizer() throws Exception {
        String token = registerOrganizerAndLogin(unique("frank"));
        String name = unique("Cup");
        long tournamentId = createTournamentAndReturnId(token, tournamentJson(name));

        getTournament(token, tournamentId).andExpect(status().isOk());
        getTournament(registerOrganizerAndLogin(unique("grace")), tournamentId)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Tournament not found"));
        mockMvc.perform(get("/api/v1/tournaments/{tournamentId}", tournamentId))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/tournaments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name").value(not(hasItem(name))));
    }

    @Test
    void publishesTournamentForEveryone() throws Exception {
        String token = registerOrganizerAndLogin(unique("henry"));
        String name = unique("Cup");
        long tournamentId = createTournamentAndReturnId(token, tournamentJson(name));

        publish(token, tournamentId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REGISTRATION_OPEN"));

        mockMvc.perform(get("/api/v1/tournaments/{tournamentId}", tournamentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(name));
        publish(token, tournamentId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Only a draft tournament can be published"));
    }

    @Test
    void rejectsPublishingAfterDeadline() throws Exception {
        String token = registerOrganizerAndLogin(unique("irene"));
        OffsetDateTime past = DEADLINE.minusDays(30);
        long tournamentId = createTournamentAndReturnId(
                token, tournamentJson(unique("Cup"), "ROUND_ROBIN", 4, 1, 5, past, PLANNED_START));

        publish(token, tournamentId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("The registration deadline must be in the future"));
    }

    @Test
    void filtersPublishedTournaments() throws Exception {
        String token = registerOrganizerAndLogin(unique("jack"));
        String name = unique("Cup");
        publish(token, createTournamentAndReturnId(token, tournamentJson(name)));
        String football = String.valueOf(sportIdOf("Football"));
        String tennis = String.valueOf(sportIdOf("Tennis"));

        mockMvc.perform(get("/api/v1/tournaments").param("sportId", football).param("status", "REGISTRATION_OPEN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name").value(hasItem(name)));
        mockMvc.perform(get("/api/v1/tournaments").param("sportId", tennis))
                .andExpect(jsonPath("$[*].name").value(not(hasItem(name))));
        mockMvc.perform(get("/api/v1/tournaments").param("status", "COMPLETED"))
                .andExpect(jsonPath("$[*].name").value(not(hasItem(name))));
        mockMvc.perform(get("/api/v1/tournaments").param("status", "UNKNOWN"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listsOwnTournamentsIncludingDrafts() throws Exception {
        String token = registerOrganizerAndLogin(unique("kate"));
        String first = unique("First");
        String second = unique("Second");
        createTournament(token, tournamentJson(first));
        createTournament(token, tournamentJson(second));

        mockMvc.perform(get("/api/v1/tournaments/mine").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].name").value(second))
                .andExpect(jsonPath("$[1].name").value(first));
        mockMvc.perform(get("/api/v1/tournaments/mine"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void changesAllSettingsOnlyWhileDraft() throws Exception {
        String token = registerOrganizerAndLogin(unique("liam"));
        long tournamentId = createTournamentAndReturnId(token, tournamentJson(unique("Cup")));
        String newName = unique("League");
        String json = tournamentJson(newName, "ROUND_ROBIN", 6, 2, 8, DEADLINE, PLANNED_START);

        updateTournament(token, tournamentId, json)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(newName))
                .andExpect(jsonPath("$.format").value("ROUND_ROBIN"))
                .andExpect(jsonPath("$.capacity").value(6))
                .andExpect(jsonPath("$.status").value("DRAFT"));
        updateTournament(token, tournamentId, tournamentJson(newName, "ROUND_ROBIN", 20, 2, 8, DEADLINE, PLANNED_START))
                .andExpect(status().isBadRequest());

        publish(token, tournamentId);
        updateTournament(token, tournamentId, json)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("All settings can be changed only while the tournament is a draft"));
    }

    @Test
    void changesDetailsAfterPublishing() throws Exception {
        String token = registerOrganizerAndLogin(unique("mia"));
        long tournamentId = createTournamentAndReturnId(token, tournamentJson(unique("Cup")));
        OffsetDateTime newStart = PLANNED_START.plusDays(2);
        updateDetails(token, tournamentId, newStart).andExpect(status().isConflict());
        publish(token, tournamentId);

        updateDetails(token, tournamentId, newStart)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value(nullValue()))
                .andExpect(jsonPath("$.plannedStartAt").value(newStart.toString()));
        updateDetails(token, tournamentId, DEADLINE.minusDays(1))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("The planned start cannot be before the registration deadline"));
    }

    @Test
    void deletesOnlyDrafts() throws Exception {
        String token = registerOrganizerAndLogin(unique("noah"));
        long draftId = createTournamentAndReturnId(token, tournamentJson(unique("Draft")));
        long publishedId = createTournamentAndReturnId(token, tournamentJson(unique("Published")));
        publish(token, publishedId);

        deleteTournament(token, draftId).andExpect(status().isNoContent());
        getTournament(token, draftId).andExpect(status().isNotFound());
        deleteTournament(token, publishedId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Only a draft tournament can be deleted"));
    }

    @Test
    void preventsOtherOrganizersFromManagingTournament() throws Exception {
        String token = registerOrganizerAndLogin(unique("olivia"));
        long tournamentId = createTournamentAndReturnId(token, tournamentJson(unique("Cup")));
        String otherToken = registerOrganizerAndLogin(unique("paul"));

        publish(otherToken, tournamentId).andExpect(status().isNotFound());
        deleteTournament(otherToken, tournamentId).andExpect(status().isNotFound());

        publish(token, tournamentId);
        updateDetails(otherToken, tournamentId, PLANNED_START)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message")
                        .value("Only the organizer of this tournament can perform this action"));
    }

    private ResultActions getTournament(String token, long tournamentId) throws Exception {
        return mockMvc.perform(get("/api/v1/tournaments/{tournamentId}", tournamentId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private ResultActions updateTournament(String token, long tournamentId, String json) throws Exception {
        return mockMvc.perform(put("/api/v1/tournaments/{tournamentId}", tournamentId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private ResultActions updateDetails(String token, long tournamentId, OffsetDateTime plannedStartAt)
            throws Exception {
        return mockMvc.perform(put("/api/v1/tournaments/{tournamentId}/details", tournamentId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"description\": \" \", \"plannedStartAt\": \"" + plannedStartAt + "\"}"));
    }

    private ResultActions deleteTournament(String token, long tournamentId) throws Exception {
        return mockMvc.perform(delete("/api/v1/tournaments/{tournamentId}", tournamentId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }
}
