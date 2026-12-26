package com.brackethub.team.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.brackethub.team.TeamIntegrationTest;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class MembershipControllerTest extends TeamIntegrationTest {

    private String captainToken;
    private long captainId;
    private String playerToken;
    private long playerId;
    private long teamId;

    @BeforeEach
    void createTeamWithOneMember() throws Exception {
        String captain = unique("captain");
        captainId = registerAndReturnId(captain);
        captainToken = accessToken(emailOf(captain), PASSWORD);
        String player = unique("player");
        playerId = registerAndReturnId(player);
        playerToken = accessToken(emailOf(player), PASSWORD);
        teamId = createTeamAndReturnId(captainToken, sportIdOf("Football"), unique("Team"));
        addMember(captainToken, teamId, player, playerToken);
    }

    @Test
    void requiresAuthentication() throws Exception {
        mockMvc.perform(delete("/api/v1/teams/{teamId}/members/{memberId}", teamId, playerId))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/teams/{teamId}/leave", teamId))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/v1/teams/{teamId}/captain", teamId))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void captainRemovesMember() throws Exception {
        removeMember(captainToken, playerId).andExpect(status().isNoContent());

        assertThat(memberCountOf(teamId)).isEqualTo(1);
        removeMember(captainToken, playerId)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("The user is not a member of this team"));
    }

    @Test
    void captainCannotRemoveThemselves() throws Exception {
        removeMember(captainToken, captainId)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("You cannot remove yourself from the team"));
    }

    @Test
    void memberLeavesAndCanJoinAnotherTeamInSameSport() throws Exception {
        leave(playerToken).andExpect(status().isNoContent());

        assertThat(memberCountOf(teamId)).isEqualTo(1);
        createTeam(playerToken, sportIdOf("Football"), unique("NewTeam"), null)
                .andExpect(status().isCreated());
    }

    @Test
    void captainCannotLeaveBeforeTransferringCaptaincy() throws Exception {
        leave(captainToken)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("The captain must transfer the captaincy before leaving the team"));

        transferCaptaincy(captainToken, playerId).andExpect(status().isNoContent());
        leave(captainToken).andExpect(status().isNoContent());
        assertThat(memberCountOf(teamId)).isEqualTo(1);
    }

    @Test
    void transfersCaptaincyToMember() throws Exception {
        transferCaptaincy(captainToken, playerId).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/teams/{teamId}/members", teamId))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].userId").value(playerId))
                .andExpect(jsonPath("$[0].role").value("CAPTAIN"))
                .andExpect(jsonPath("$[1].userId").value(captainId))
                .andExpect(jsonPath("$[1].role").value("MEMBER"));
        removeMember(captainToken, playerId).andExpect(status().isForbidden());
    }

    @Test
    void rejectsInvalidCaptaincyTransfers() throws Exception {
        long outsiderId = registerAndReturnId(unique("outsider"));

        transferCaptaincy(captainToken, captainId)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("You are already the captain of this team"));
        transferCaptaincy(captainToken, outsiderId)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("The user is not a member of this team"));
        transferCaptaincy(captainToken, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.userId").exists());
    }

    @Test
    void allowsOnlyCaptainToManageMembers() throws Exception {
        String outsiderToken = registerAndLogin(unique("outsider"));

        removeMember(playerToken, captainId)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Only the team captain can perform this action"));
        transferCaptaincy(playerToken, playerId).andExpect(status().isForbidden());
        leave(outsiderToken).andExpect(status().isNotFound());
    }

    @Test
    void keepsMembersOfArchivedTeam() throws Exception {
        archive(teamId);

        removeMember(captainToken, playerId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("An archived team cannot be changed"));
        leave(playerToken).andExpect(status().isConflict());
        transferCaptaincy(captainToken, playerId).andExpect(status().isConflict());
        assertThat(memberCountOf(teamId)).isEqualTo(2);
    }

    @Test
    void keepsOneCaptainWhenNewCaptainLeavesDuringTransfer() throws Exception {
        List<Integer> statuses = runWhileLocked(
                this::lockPlayerMembership,
                () -> transferCaptaincy(captainToken, playerId).andReturn().getResponse().getStatus(),
                () -> leave(playerToken).andReturn().getResponse().getStatus());

        assertThat(statuses).containsOnlyOnce(204);
        assertThat(captainCount()).isEqualTo(1);
    }

    private void lockPlayerMembership() {
        jdbcClient.sql("SELECT user_id FROM team_members WHERE team_id = :teamId AND user_id = :userId FOR UPDATE")
                .param("teamId", teamId)
                .param("userId", playerId)
                .query(Long.class)
                .single();
    }

    private long captainCount() {
        return jdbcClient.sql("SELECT COUNT(*) FROM team_members WHERE team_id = :teamId AND role = 'CAPTAIN'")
                .param("teamId", teamId)
                .query(Long.class)
                .single();
    }

    private ResultActions removeMember(String token, long memberId) throws Exception {
        return mockMvc.perform(delete("/api/v1/teams/{teamId}/members/{memberId}", teamId, memberId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private ResultActions leave(String token) throws Exception {
        return mockMvc.perform(post("/api/v1/teams/{teamId}/leave", teamId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private ResultActions transferCaptaincy(String token, Long newCaptainId) throws Exception {
        return mockMvc.perform(put("/api/v1/teams/{teamId}/captain", teamId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"userId\": " + newCaptainId + "}"));
    }
}
