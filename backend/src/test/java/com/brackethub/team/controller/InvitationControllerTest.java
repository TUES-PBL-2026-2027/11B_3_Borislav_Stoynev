package com.brackethub.team.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.brackethub.team.TeamIntegrationTest;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

class InvitationControllerTest extends TeamIntegrationTest {

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Test
    void requiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/invitations"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/teams/{teamId}/invitations", 1))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void captainInvitesUserIgnoringUsernameCase() throws Exception {
        String captain = unique("alice");
        String captainToken = registerAndLogin(captain);
        String teamName = unique("Lions");
        long teamId = createTeamAndReturnId(captainToken, sportIdOf("Football"), teamName);
        String player = unique("bob");
        String playerToken = registerAndLogin(player);

        invite(captainToken, teamId, "  " + player.toUpperCase() + "  ")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.teamId").value(teamId))
                .andExpect(jsonPath("$.teamName").value(teamName))
                .andExpect(jsonPath("$.sportName").value("Football"))
                .andExpect(jsonPath("$.invitedUsername").value(player))
                .andExpect(jsonPath("$.invitedByUsername").value(captain))
                .andExpect(jsonPath("$.status").value("PENDING"));

        getMyInvitations(playerToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].teamName").value(teamName));
        getTeamInvitations(captainToken, teamId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].invitedUsername").value(player));
    }

    @Test
    void rejectsInvalidInvitations() throws Exception {
        String captain = unique("carol");
        String captainToken = registerAndLogin(captain);
        long teamId = createTeamAndReturnId(captainToken, sportIdOf("Football"), unique("Tigers"));

        invite(captainToken, teamId, "  ")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.username").exists());
        invite(captainToken, teamId, captain)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("You cannot invite yourself"));
        invite(captainToken, teamId, unique("ghost"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("User not found"));
        invite(captainToken, Long.MAX_VALUE, captain)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Team not found"));
    }

    @Test
    void allowsOnlyCaptainToManageInvitations() throws Exception {
        long teamId = createTeamAndReturnId(
                registerAndLogin(unique("dave")), sportIdOf("Football"), unique("Wolves"));
        String other = unique("erin");
        String otherToken = registerAndLogin(other);

        invite(otherToken, teamId, other)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Only the team captain can perform this action"));
        getTeamInvitations(otherToken, teamId)
                .andExpect(status().isForbidden());
    }

    @Test
    void rejectsSecondPendingInvitationToSameTeam() throws Exception {
        String captainToken = registerAndLogin(unique("frank"));
        long teamId = createTeamAndReturnId(captainToken, sportIdOf("Football"), unique("Eagles"));
        String player = unique("grace");
        registerAndLogin(player);
        invite(captainToken, teamId, player).andExpect(status().isCreated());

        invite(captainToken, teamId, player)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("The user already has a pending invitation to this team"));
    }

    @Test
    void rejectsInvitingUserWithActiveTeamInSameSport() throws Exception {
        String captainToken = registerAndLogin(unique("henry"));
        long footballTeamId = createTeamAndReturnId(captainToken, sportIdOf("Football"), unique("Hawks"));
        long basketballTeamId = createTeamAndReturnId(captainToken, sportIdOf("Basketball"), unique("Hawks"));
        String player = unique("irene");
        createTeam(registerAndLogin(player), sportIdOf("Football"), unique("Sharks"), null);

        invite(captainToken, footballTeamId, player)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("The user is already a member of an active team in this sport"));
        invite(captainToken, basketballTeamId, player)
                .andExpect(status().isCreated());
    }

    @Test
    void rejectsInvitationsToArchivedTeam() throws Exception {
        String captainToken = registerAndLogin(unique("jack"));
        long teamId = createTeamAndReturnId(captainToken, sportIdOf("Football"), unique("Foxes"));
        String player = unique("kate");
        String playerToken = registerAndLogin(player);
        long invitationId = inviteAndReturnId(captainToken, teamId, player);
        archive(teamId);

        invite(captainToken, teamId, player)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("An archived team cannot be changed"));
        accept(playerToken, invitationId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("An archived team cannot be changed"));
        assertThat(statusOf(invitationId)).isEqualTo("PENDING");
    }

    @Test
    void acceptingInvitationAddsMember() throws Exception {
        String captainToken = registerAndLogin(unique("liam"));
        long teamId = createTeamAndReturnId(captainToken, sportIdOf("Football"), unique("Bears"));
        String player = unique("mia");
        String playerToken = registerAndLogin(player);
        long invitationId = inviteAndReturnId(captainToken, teamId, player);

        accept(playerToken, invitationId).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/teams/{teamId}/members", teamId))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[1].username").value(player))
                .andExpect(jsonPath("$[1].role").value("MEMBER"));
        getMyInvitations(playerToken).andExpect(jsonPath("$", hasSize(0)));
        getTeamInvitations(captainToken, teamId).andExpect(jsonPath("$", hasSize(0)));
        accept(playerToken, invitationId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("The invitation has already been answered"));
        invite(captainToken, teamId, player)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("The user is already a member of this team"));
    }

    @Test
    void rejectedUserCanBeInvitedAgain() throws Exception {
        String captainToken = registerAndLogin(unique("noah"));
        long teamId = createTeamAndReturnId(captainToken, sportIdOf("Football"), unique("Owls"));
        String player = unique("olivia");
        String playerToken = registerAndLogin(player);
        long invitationId = inviteAndReturnId(captainToken, teamId, player);

        reject(playerToken, invitationId).andExpect(status().isNoContent());

        assertThat(statusOf(invitationId)).isEqualTo("REJECTED");
        assertThat(memberCountOf(teamId)).isEqualTo(1);
        accept(playerToken, invitationId).andExpect(status().isConflict());
        invite(captainToken, teamId, player).andExpect(status().isCreated());
    }

    @Test
    void hidesInvitationsOfOtherUsers() throws Exception {
        String captainToken = registerAndLogin(unique("paul"));
        long teamId = createTeamAndReturnId(captainToken, sportIdOf("Football"), unique("Rams"));
        String player = unique("quinn");
        registerAndLogin(player);
        long invitationId = inviteAndReturnId(captainToken, teamId, player);
        String otherToken = registerAndLogin(unique("rose"));

        accept(otherToken, invitationId)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Invitation not found"));
        reject(captainToken, invitationId).andExpect(status().isNotFound());
        getMyInvitations(otherToken).andExpect(jsonPath("$", hasSize(0)));
        assertThat(statusOf(invitationId)).isEqualTo("PENDING");
    }

    @Test
    void keepsInvitationPendingWhenUserHasJoinedAnotherTeamInSport() throws Exception {
        String captainToken = registerAndLogin(unique("sam"));
        long teamId = createTeamAndReturnId(captainToken, sportIdOf("Football"), unique("Goats"));
        String player = unique("tina");
        String playerToken = registerAndLogin(player);
        long invitationId = inviteAndReturnId(captainToken, teamId, player);
        createTeam(playerToken, sportIdOf("Football"), unique("Bees"), null);

        accept(playerToken, invitationId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("You are already a member of an active team in this sport"));
        assertThat(statusOf(invitationId)).isEqualTo("PENDING");
        assertThat(memberCountOf(teamId)).isEqualTo(1);
    }

    @Test
    void joinsOnlyOneTeamWhenTwoInvitationsInSameSportAreAcceptedAtOnce() throws Exception {
        String player = unique("uma");
        String playerToken = registerAndLogin(player);
        long firstId = inviteToNewTeam(player);
        long secondId = inviteToNewTeam(player);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Future<Integer>> results = transactionTemplate.execute(transaction -> {
                lockUser(player);
                List<Future<Integer>> submitted = List.of(
                        executor.submit(() -> accept(playerToken, firstId).andReturn().getResponse().getStatus()),
                        executor.submit(() -> accept(playerToken, secondId).andReturn().getResponse().getStatus()));
                jdbcClient.sql("SELECT pg_sleep(0.5)").query().listOfRows();
                return submitted;
            });

            assertThat(List.of(results.get(0).get(), results.get(1).get())).containsExactlyInAnyOrder(204, 409);
        } finally {
            executor.shutdown();
        }
        assertThat(List.of(statusOf(firstId), statusOf(secondId))).containsExactlyInAnyOrder("ACCEPTED", "PENDING");
    }

    @Test
    void storesOnlyOneAnswerWhenAcceptAndRejectArriveAtOnce() throws Exception {
        String captainToken = registerAndLogin(unique("victor"));
        long teamId = createTeamAndReturnId(captainToken, sportIdOf("Football"), unique("Cats"));
        String player = unique("wendy");
        String playerToken = registerAndLogin(player);
        long invitationId = inviteAndReturnId(captainToken, teamId, player);

        List<Integer> statuses = runAtOnce(
                () -> accept(playerToken, invitationId).andReturn().getResponse().getStatus(),
                () -> reject(playerToken, invitationId).andReturn().getResponse().getStatus());

        assertThat(statuses).containsExactlyInAnyOrder(204, 409);
        boolean accepted = statuses.get(0) == 204;
        assertThat(statusOf(invitationId)).isEqualTo(accepted ? "ACCEPTED" : "REJECTED");
        assertThat(memberCountOf(teamId)).isEqualTo(accepted ? 2 : 1);
    }

    private List<Integer> runAtOnce(Callable<Integer> first, Callable<Integer> second) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> firstResult = executor.submit(() -> {
                start.await();
                return first.call();
            });
            Future<Integer> secondResult = executor.submit(() -> {
                start.await();
                return second.call();
            });
            start.countDown();
            return List.of(firstResult.get(), secondResult.get());
        } finally {
            executor.shutdown();
        }
    }

    private void lockUser(String username) {
        jdbcClient.sql("SELECT user_id FROM users WHERE username = :username FOR UPDATE")
                .param("username", username)
                .query(Long.class)
                .single();
    }

    private long inviteToNewTeam(String player) throws Exception {
        String captainToken = registerAndLogin(unique("captain"));
        long teamId = createTeamAndReturnId(captainToken, sportIdOf("Football"), unique("Team"));
        return inviteAndReturnId(captainToken, teamId, player);
    }

    private long inviteAndReturnId(String token, long teamId, String username) throws Exception {
        String body = invite(token, teamId, username).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private String statusOf(long invitationId) {
        return jdbcClient.sql("SELECT status FROM team_invitations WHERE invitation_id = :invitationId")
                .param("invitationId", invitationId)
                .query(String.class)
                .single();
    }

    private long memberCountOf(long teamId) {
        return jdbcClient.sql("SELECT COUNT(*) FROM team_members WHERE team_id = :teamId")
                .param("teamId", teamId)
                .query(Long.class)
                .single();
    }

    private ResultActions invite(String token, long teamId, String username) throws Exception {
        return mockMvc.perform(post("/api/v1/teams/{teamId}/invitations", teamId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\": \"" + username + "\"}"));
    }

    private ResultActions getMyInvitations(String token) throws Exception {
        return mockMvc.perform(get("/api/v1/invitations").header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private ResultActions getTeamInvitations(String token, long teamId) throws Exception {
        return mockMvc.perform(get("/api/v1/teams/{teamId}/invitations", teamId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private ResultActions accept(String token, long invitationId) throws Exception {
        return mockMvc.perform(post("/api/v1/invitations/{invitationId}/accept", invitationId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private ResultActions reject(String token, long invitationId) throws Exception {
        return mockMvc.perform(post("/api/v1/invitations/{invitationId}/reject", invitationId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }
}
