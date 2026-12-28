package com.brackethub.tournament.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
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

class TournamentStartTest extends TournamentIntegrationTest {

    private String organizerToken;
    private String captainToken;
    private long teamId;

    @BeforeEach
    void createOrganizerAndTeam() throws Exception {
        organizerToken = registerOrganizerAndLogin(unique("organizer"));
        captainToken = registerAndLogin(unique("captain"));
        teamId = createTeamAndReturnId(captainToken, sportIdOf("Football"), unique("Lions"));
    }

    @Test
    void startsKnockoutTournamentWithLinkedMatches() throws Exception {
        long tournamentId = openTournament(organizerToken, tournamentJson(unique("Cup")));
        approve(tournamentId, teamId);
        approveNewTeams(tournamentId, 3);
        passDeadline(tournamentId);

        start(organizerToken, tournamentId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        long finalId = finalMatchIdOf(tournamentId);
        getMatches(tournamentId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[?(@.roundNumber == 1)].status", everyItem(is("READY"))))
                .andExpect(jsonPath("$[?(@.roundNumber == 1)].nextMatchId", everyItem(is((int) finalId))))
                .andExpect(jsonPath("$[0].teamAName").isNotEmpty())
                .andExpect(jsonPath("$[0].nextMatchSlot").value("A"))
                .andExpect(jsonPath("$[1].nextMatchSlot").value("B"))
                .andExpect(jsonPath("$[2].id").value(finalId))
                .andExpect(jsonPath("$[2].status").value("PENDING"))
                .andExpect(jsonPath("$[2].teamAId").value(nullValue()))
                .andExpect(jsonPath("$[2].teamAName").value(nullValue()))
                .andExpect(jsonPath("$[2].nextMatchId").value(nullValue()));
    }

    @Test
    void startsRoundRobinTournamentWithEveryPair() throws Exception {
        long tournamentId = openRoundRobin(1);
        approve(tournamentId, teamId);
        approveNewTeams(tournamentId, 2);
        passDeadline(tournamentId);

        start(organizerToken, tournamentId).andExpect(status().isOk());

        getMatches(tournamentId)
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[*].roundNumber", containsInAnyOrder(1, 2, 3)))
                .andExpect(jsonPath("$[*].status", everyItem(is("READY"))));
    }

    @Test
    void notifiesCaptainsAndRejectsPendingTeams() throws Exception {
        long tournamentId = openRoundRobin(1);
        approve(tournamentId, teamId);
        approveNewTeams(tournamentId, 2);
        String pendingCaptain = registerAndLogin(unique("captain"));
        long pendingTeamId = createTeamAndReturnId(pendingCaptain, sportIdOf("Football"), unique("Late"));
        submit(pendingCaptain, tournamentId, pendingTeamId);
        passDeadline(tournamentId);

        start(organizerToken, tournamentId);

        getNotifications(captainToken)
                .andExpect(jsonPath("$[*].type", containsInAnyOrder("REGISTRATION_APPROVED", "TOURNAMENT_STARTED")));
        getNotifications(pendingCaptain)
                .andExpect(jsonPath("$[*].type", is(List.of("REGISTRATION_REJECTED"))));
        mockMvc.perform(get("/api/v1/teams/{teamId}/registrations", pendingTeamId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + pendingCaptain))
                .andExpect(jsonPath("$[0].status").value("REJECTED"))
                .andExpect(jsonPath("$[0].reviewedAt").isNotEmpty());
        archiveTeam(pendingCaptain, pendingTeamId).andExpect(status().isOk());
        archiveTeam(captainToken, teamId).andExpect(status().isConflict());
    }

    @Test
    void startsOnlyAfterDeadlineWithEnoughTeams() throws Exception {
        long tournamentId = openRoundRobin(1);
        approve(tournamentId, teamId);
        approveNewTeams(tournamentId, 1);

        start(organizerToken, tournamentId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("The tournament can be started only after the registration deadline"));

        passDeadline(tournamentId);
        start(organizerToken, tournamentId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("The tournament needs between 3 and 8 teams to start, approved so far: 2"));
        getMatches(tournamentId).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void allowsOnlyOwnOrganizerToStart() throws Exception {
        long tournamentId = openRoundRobin(1);

        mockMvc.perform(post("/api/v1/tournaments/{tournamentId}/start", tournamentId))
                .andExpect(status().isUnauthorized());
        start(captainToken, tournamentId).andExpect(status().isForbidden());
        start(registerOrganizerAndLogin(unique("organizer")), tournamentId).andExpect(status().isForbidden());
        long draftId = createTournamentAndReturnId(organizerToken, tournamentJson(unique("Draft")));
        start(organizerToken, draftId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Only a tournament that is open for registration can be started"));
        getMatches(draftId).andExpect(status().isNotFound());
    }

    @Test
    void startsOnlyOnceWhenTwoRequestsArriveAtOnce() throws Exception {
        long tournamentId = openRoundRobin(1);
        approve(tournamentId, teamId);
        approveNewTeams(tournamentId, 2);
        passDeadline(tournamentId);

        List<Integer> statuses = runWhileLocked(
                this::lockTeamRow,
                () -> start(organizerToken, tournamentId).andReturn().getResponse().getStatus(),
                () -> start(organizerToken, tournamentId).andReturn().getResponse().getStatus());

        assertThat(statuses).containsExactlyInAnyOrder(200, 409);
        getMatches(tournamentId).andExpect(jsonPath("$", hasSize(3)));
    }

    @Test
    void everyApprovedTeamHasMatchesWhenApprovalArrivesDuringStart() throws Exception {
        long tournamentId = openRoundRobin(1);
        approve(tournamentId, teamId);
        approveNewTeams(tournamentId, 2);
        long lateTeamId = submitNewTeam(tournamentId);
        passDeadline(tournamentId);

        List<Integer> statuses = runWhileLocked(
                this::lockTeamRow,
                () -> start(organizerToken, tournamentId).andReturn().getResponse().getStatus(),
                () -> review(organizerToken, tournamentId, lateTeamId, "approve")
                        .andReturn().getResponse().getStatus());

        boolean lateTeamApproved = statuses.get(1) == 200;
        assertThat(statuses.get(0)).isEqualTo(200);
        getMatches(tournamentId).andExpect(jsonPath("$", hasSize(lateTeamApproved ? 6 : 3)));
    }

    @Test
    void neverStartsWithTooSmallTeamWhenPlayerLeavesAtOnce() throws Exception {
        String player = unique("player");
        String playerToken = registerAndLogin(player);
        addMember(captainToken, teamId, player, playerToken);
        long tournamentId = openRoundRobin(2);
        approve(tournamentId, teamId);
        approveNewTeamsOfTwo(tournamentId, 2);
        passDeadline(tournamentId);

        List<Integer> statuses = runWhileLocked(
                this::lockMemberRows,
                () -> leave(playerToken).andReturn().getResponse().getStatus(),
                () -> start(organizerToken, tournamentId).andReturn().getResponse().getStatus());

        assertThat(statuses).containsOnlyOnce(409).containsAnyOf(200, 204);
    }

    private long openRoundRobin(int minTeamSize) throws Exception {
        return openTournament(organizerToken,
                tournamentJson(unique("League"), "ROUND_ROBIN", 8, minTeamSize, 5, DEADLINE, PLANNED_START));
    }

    private void approve(long tournamentId, long approvedTeamId) throws Exception {
        submit(captainToken, tournamentId, approvedTeamId);
        review(organizerToken, tournamentId, approvedTeamId, "approve").andExpect(status().isOk());
    }

    private void approveNewTeams(long tournamentId, int count) throws Exception {
        for (int i = 0; i < count; i++) {
            review(organizerToken, tournamentId, submitNewTeam(tournamentId), "approve").andExpect(status().isOk());
        }
    }

    private void approveNewTeamsOfTwo(long tournamentId, int count) throws Exception {
        for (int i = 0; i < count; i++) {
            String newCaptainToken = registerAndLogin(unique("captain"));
            long newTeamId = createTeamAndReturnId(newCaptainToken, sportIdOf("Football"), unique("Team"));
            String player = unique("player");
            addMember(newCaptainToken, newTeamId, player, registerAndLogin(player));
            submit(newCaptainToken, tournamentId, newTeamId);
            review(organizerToken, tournamentId, newTeamId, "approve").andExpect(status().isOk());
        }
    }

    private long finalMatchIdOf(long tournamentId) {
        return jdbcClient.sql("SELECT match_id FROM matches WHERE tournament_id = :tournamentId AND round_number = 2")
                .param("tournamentId", tournamentId)
                .query(Long.class)
                .single();
    }

    private void lockTeamRow() {
        jdbcClient.sql("SELECT team_id FROM teams WHERE team_id = :teamId FOR UPDATE")
                .param("teamId", teamId)
                .query(Long.class)
                .single();
    }

    private void lockMemberRows() {
        jdbcClient.sql("SELECT user_id FROM team_members WHERE team_id = :teamId FOR UPDATE")
                .param("teamId", teamId)
                .query(Long.class)
                .list();
    }

    private ResultActions getMatches(long tournamentId) throws Exception {
        return mockMvc.perform(get("/api/v1/tournaments/{tournamentId}/matches", tournamentId));
    }

    private ResultActions leave(String token) throws Exception {
        return mockMvc.perform(post("/api/v1/teams/{teamId}/leave", teamId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }
}
