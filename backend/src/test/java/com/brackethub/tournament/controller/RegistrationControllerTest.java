package com.brackethub.tournament.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.brackethub.tournament.TournamentIntegrationTest;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

class RegistrationControllerTest extends TournamentIntegrationTest {

    private String organizerToken;
    private String captainToken;
    private String tournamentName;
    private String teamName;
    private long tournamentId;
    private long teamId;

    @BeforeEach
    void openTournamentAndCreateTeam() throws Exception {
        organizerToken = registerOrganizerAndLogin(unique("organizer"));
        tournamentName = unique("Cup");
        tournamentId = openTournament(organizerToken, tournamentJson(tournamentName));
        captainToken = registerAndLogin(unique("captain"));
        teamName = unique("Lions");
        teamId = createTeamAndReturnId(captainToken, sportIdOf("Football"), teamName);
    }

    @Test
    void captainSubmitsRegistration() throws Exception {
        submit(captainToken, tournamentId, teamId)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tournamentId").value(tournamentId))
                .andExpect(jsonPath("$.teamName").value(teamName))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.reviewedAt").value(nullValue()));

        submit(captainToken, tournamentId, teamId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("The team is already registered for this tournament"));
    }

    @Test
    void allowsOnlyCaptainToSubmitAndWithdraw() throws Exception {
        String otherToken = registerAndLogin(unique("other"));

        mockMvc.perform(post("/api/v1/tournaments/{tournamentId}/registrations", tournamentId))
                .andExpect(status().isUnauthorized());
        submit(otherToken, tournamentId, teamId)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Only the team captain can perform this action"));
        submit(captainToken, tournamentId, teamId);
        review(otherToken, tournamentId, teamId, "withdraw").andExpect(status().isForbidden());
    }

    @Test
    void rejectsSubmittingWhenRegistrationIsNotOpen() throws Exception {
        long draftId = createTournamentAndReturnId(organizerToken, tournamentJson(unique("Draft")));
        submit(captainToken, draftId, teamId).andExpect(status().isNotFound());

        passDeadline(tournamentId);
        submit(captainToken, tournamentId, teamId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("The registration deadline has passed"));

        cancel(organizerToken, tournamentId);
        submit(captainToken, tournamentId, teamId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("The tournament is not open for registration"));
    }

    @Test
    void rejectsTeamsThatAreNotEligible() throws Exception {
        long tennisTeamId = createTeamAndReturnId(captainToken, sportIdOf("Tennis"), unique("Tennis"));
        submit(captainToken, tournamentId, tennisTeamId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(endsWith("plays a different sport")));

        long bigTeamsId = openTournament(organizerToken,
                tournamentJson(unique("Big"), "ROUND_ROBIN", 4, 2, 5, DEADLINE, PLANNED_START));
        submit(captainToken, bigTeamsId, teamId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Team " + teamName + " must have between 2 and 5 members"));

        long organizerTeamId = createTeamAndReturnId(organizerToken, sportIdOf("Football"), unique("Own"));
        submit(organizerToken, tournamentId, organizerTeamId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("The organizer cannot play in their own tournament"));

        archive(teamId);
        submit(captainToken, tournamentId, teamId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Team " + teamName + " is archived"));
    }

    @Test
    void approvesRegistrationAndNotifiesCaptain() throws Exception {
        submit(captainToken, tournamentId, teamId);

        review(organizerToken, tournamentId, teamId, "approve")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.reviewedAt").isNotEmpty());

        getNotifications(captainToken)
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].type").value("REGISTRATION_APPROVED"))
                .andExpect(jsonPath("$[0].message").value("Team " + teamName + " was approved for " + tournamentName))
                .andExpect(jsonPath("$[0].targetPath").value("/tournaments/" + tournamentId));
        mockMvc.perform(get("/api/v1/tournaments/{tournamentId}", tournamentId))
                .andExpect(jsonPath("$.approvedTeamCount").value(1));
        review(organizerToken, tournamentId, teamId, "approve")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Only a pending registration can be approved"));
    }

    @Test
    void rejectedTeamCanSubmitAgain() throws Exception {
        submit(captainToken, tournamentId, teamId);

        review(organizerToken, tournamentId, teamId, "reject")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));
        getNotifications(captainToken)
                .andExpect(jsonPath("$[0].type").value("REGISTRATION_REJECTED"));
        review(organizerToken, tournamentId, teamId, "reject").andExpect(status().isConflict());

        submit(captainToken, tournamentId, teamId)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.reviewedAt").value(nullValue()));
    }

    @Test
    void captainWithdrawsRegistration() throws Exception {
        submit(captainToken, tournamentId, teamId);
        review(organizerToken, tournamentId, teamId, "approve");

        review(captainToken, tournamentId, teamId, "withdraw")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WITHDRAWN"));

        review(captainToken, tournamentId, teamId, "withdraw").andExpect(status().isConflict());
        review(organizerToken, tournamentId, teamId, "approve").andExpect(status().isConflict());
        submit(captainToken, tournamentId, teamId).andExpect(status().isCreated());
    }

    @Test
    void checksEligibilityAgainOnApproval() throws Exception {
        long smallTeamsId = openTournament(organizerToken,
                tournamentJson(unique("Small"), "ROUND_ROBIN", 4, 1, 1, DEADLINE, PLANNED_START));
        submit(captainToken, smallTeamsId, teamId).andExpect(status().isCreated());
        String player = unique("player");
        addMember(captainToken, teamId, player, registerAndLogin(player));

        review(organizerToken, smallTeamsId, teamId, "approve")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Team " + teamName + " must have between 1 and 1 members"));
    }

    @Test
    void neverApprovesMoreTeamsThanCapacity() throws Exception {
        long smallId = openTournament(organizerToken,
                tournamentJson(unique("Small"), "ROUND_ROBIN", 3, 1, 5, DEADLINE, PLANNED_START));
        review(organizerToken, smallId, submitNewTeam(smallId), "approve");
        review(organizerToken, smallId, submitNewTeam(smallId), "approve");
        long thirdId = submitNewTeam(smallId);
        long fourthId = submitNewTeam(smallId);

        List<Integer> statuses = runWhileLocked(
                () -> lockRegistrations(smallId),
                () -> review(organizerToken, smallId, thirdId, "approve").andReturn().getResponse().getStatus(),
                () -> review(organizerToken, smallId, fourthId, "approve").andReturn().getResponse().getStatus());

        assertThat(statuses).containsExactlyInAnyOrder(200, 409);
        mockMvc.perform(get("/api/v1/tournaments/{tournamentId}", smallId))
                .andExpect(jsonPath("$.approvedTeamCount").value(3));
    }

    @Test
    void showsRegistrationsOnlyToOrganizer() throws Exception {
        submit(captainToken, tournamentId, teamId);

        getRegistrations(organizerToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].teamName").value(teamName));
        getRegistrations(captainToken).andExpect(status().isForbidden());
        String otherOrganizer = registerOrganizerAndLogin(unique("organizer"));
        getRegistrations(otherOrganizer).andExpect(status().isForbidden());
        review(otherOrganizer, tournamentId, teamId, "approve").andExpect(status().isForbidden());
    }

    @Test
    void showsOnlyApprovedTeamsToEveryone() throws Exception {
        submit(captainToken, tournamentId, teamId);
        submitNewTeam(tournamentId);
        review(organizerToken, tournamentId, teamId, "approve");

        mockMvc.perform(get("/api/v1/tournaments/{tournamentId}/teams", tournamentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].teamId").value(teamId))
                .andExpect(jsonPath("$[0].teamName").value(teamName));
    }

    @Test
    void showsTeamRegistrationsOnlyToMembers() throws Exception {
        submit(captainToken, tournamentId, teamId);

        getTeamRegistrations(captainToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].tournamentName").value(tournamentName))
                .andExpect(jsonPath("$[0].tournamentStatus").value("REGISTRATION_OPEN"))
                .andExpect(jsonPath("$[0].status").value("PENDING"));
        getTeamRegistrations(organizerToken).andExpect(status().isForbidden());
    }

    @Test
    void cancellingTournamentNotifiesOnlyActiveTeams() throws Exception {
        submit(captainToken, tournamentId, teamId);
        String rejectedCaptain = registerAndLogin(unique("captain"));
        long rejectedTeamId = createTeamAndReturnId(rejectedCaptain, sportIdOf("Football"), unique("Team"));
        submit(rejectedCaptain, tournamentId, rejectedTeamId);
        review(organizerToken, tournamentId, rejectedTeamId, "reject");

        cancel(captainToken, tournamentId).andExpect(status().isForbidden());
        cancel(organizerToken, tournamentId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        getNotifications(captainToken)
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].type").value("TOURNAMENT_CANCELLED"))
                .andExpect(jsonPath("$[0].message").value(tournamentName + " was cancelled"));
        getNotifications(rejectedCaptain)
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].type").value("REGISTRATION_REJECTED"));
        review(organizerToken, tournamentId, teamId, "approve").andExpect(status().isConflict());
        cancel(organizerToken, tournamentId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Only a tournament that is open for registration can be cancelled"));
    }

    private void passDeadline(long id) {
        jdbcClient.sql("""
                        UPDATE tournaments SET registration_deadline = CURRENT_TIMESTAMP - INTERVAL '1 hour'
                        WHERE tournament_id = :tournamentId
                        """)
                .param("tournamentId", id)
                .update();
    }

    private void lockRegistrations(long id) {
        jdbcClient.sql("SELECT team_id FROM tournament_registrations WHERE tournament_id = :tournamentId FOR UPDATE")
                .param("tournamentId", id)
                .query(Long.class)
                .list();
    }

    private ResultActions cancel(String token, long id) throws Exception {
        return mockMvc.perform(post("/api/v1/tournaments/{tournamentId}/cancel", id)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private ResultActions getRegistrations(String token) throws Exception {
        return mockMvc.perform(get("/api/v1/tournaments/{tournamentId}/registrations", tournamentId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private ResultActions getTeamRegistrations(String token) throws Exception {
        return mockMvc.perform(get("/api/v1/teams/{teamId}/registrations", teamId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private ResultActions getNotifications(String token) throws Exception {
        return mockMvc.perform(get("/api/v1/notifications").header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }
}
