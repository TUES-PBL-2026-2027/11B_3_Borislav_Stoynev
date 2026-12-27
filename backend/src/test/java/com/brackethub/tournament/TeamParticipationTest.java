package com.brackethub.tournament;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.brackethub.tournament.api.TournamentStatus;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class TeamParticipationTest extends TournamentIntegrationTest {

    private static final String ROSTER_LOCKED = "The roster is locked while the team plays in an active tournament";

    private String organizerToken;
    private String captainToken;
    private String playerToken;
    private long playerId;
    private long tournamentId;
    private long teamId;

    @BeforeEach
    void openTournamentAndCreateTeamWithOneMember() throws Exception {
        organizerToken = registerOrganizerAndLogin(unique("organizer"));
        tournamentId = openTournament(organizerToken, tournamentJson(unique("Cup")));
        captainToken = registerAndLogin(unique("captain"));
        teamId = createTeamAndReturnId(captainToken, sportIdOf("Football"), unique("Lions"));
        String player = unique("player");
        playerId = registerAndReturnId(player);
        playerToken = accessToken(emailOf(player), PASSWORD);
        addMember(captainToken, teamId, player, playerToken);
    }

    @Test
    void locksRosterDuringActiveTournament() throws Exception {
        String invited = unique("invited");
        String invitedToken = registerAndLogin(invited);
        long invitationId = inviteAndReturnId(captainToken, teamId, invited);
        String outsider = unique("outsider");
        registerAndLogin(outsider);
        approveTeam();
        changeStatus(TournamentStatus.IN_PROGRESS);

        invite(captainToken, teamId, outsider).andExpect(status().isConflict());
        accept(invitedToken, invitationId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(ROSTER_LOCKED));
        removePlayer().andExpect(status().isConflict());
        leaveAsPlayer().andExpect(status().isConflict());
        transferCaptaincyToPlayer().andExpect(status().isConflict());
        assertThat(memberCountOf(teamId)).isEqualTo(2);

        changeStatus(TournamentStatus.COMPLETED);
        accept(invitedToken, invitationId).andExpect(status().isNoContent());
        leaveAsPlayer().andExpect(status().isNoContent());
    }

    @Test
    void keepsRosterUnlockedBeforeTournamentStarts() throws Exception {
        approveTeam();

        removePlayer().andExpect(status().isNoContent());
    }

    @Test
    void keepsRosterUnlockedForTeamsThatDoNotPlay() throws Exception {
        submit(captainToken, tournamentId, teamId);
        review(organizerToken, tournamentId, teamId, "reject");
        changeStatus(TournamentStatus.IN_PROGRESS);

        leaveAsPlayer().andExpect(status().isNoContent());
        archiveTeam(captainToken, teamId).andExpect(status().isOk());
    }

    @Test
    void archivesTeamOnlyAfterWithdrawingFromOpenTournament() throws Exception {
        submit(captainToken, tournamentId, teamId);
        archiveTeam(captainToken, teamId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Withdraw the team from its open tournaments before archiving it"));

        review(captainToken, tournamentId, teamId, "withdraw");
        archiveTeam(captainToken, teamId).andExpect(status().isOk());
    }

    @Test
    void archivesTeamOnlyAfterActiveTournamentEnds() throws Exception {
        approveTeam();
        changeStatus(TournamentStatus.IN_PROGRESS);
        archiveTeam(captainToken, teamId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("A team cannot be archived while it plays in an active tournament"));

        changeStatus(TournamentStatus.COMPLETED);
        archiveTeam(captainToken, teamId).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/tournaments/{tournamentId}/teams", tournamentId))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].teamId").value(teamId));
    }

    @Test
    void neverDeletesTeamWithTournamentHistory() throws Exception {
        submit(captainToken, tournamentId, teamId);
        review(captainToken, tournamentId, teamId, "withdraw");

        deleteTeam(captainToken, teamId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("A team with tournament history can only be archived"));
    }

    @Test
    void neverRegistersArchivedTeamWhenBothRequestsArriveAtOnce() throws Exception {
        List<Integer> statuses = runWhileLocked(
                this::lockTeamRow,
                () -> archiveTeam(captainToken, teamId).andReturn().getResponse().getStatus(),
                () -> submit(captainToken, tournamentId, teamId).andReturn().getResponse().getStatus());

        assertThat(statuses).containsOnlyOnce(409).containsAnyOf(200, 201);
    }

    private void approveTeam() throws Exception {
        submit(captainToken, tournamentId, teamId);
        review(organizerToken, tournamentId, teamId, "approve");
    }

    private void changeStatus(TournamentStatus status) {
        jdbcClient.sql("UPDATE tournaments SET status = :status WHERE tournament_id = :tournamentId")
                .param("status", status.name())
                .param("tournamentId", tournamentId)
                .update();
    }

    private void lockTeamRow() {
        jdbcClient.sql("SELECT team_id FROM teams WHERE team_id = :teamId FOR UPDATE")
                .param("teamId", teamId)
                .query(Long.class)
                .single();
    }

    private ResultActions removePlayer() throws Exception {
        return perform(delete("/api/v1/teams/{teamId}/members/{memberId}", teamId, playerId), captainToken);
    }

    private ResultActions leaveAsPlayer() throws Exception {
        return perform(post("/api/v1/teams/{teamId}/leave", teamId), playerToken);
    }

    private ResultActions transferCaptaincyToPlayer() throws Exception {
        return perform(put("/api/v1/teams/{teamId}/captain", teamId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"userId\": " + playerId + "}"), captainToken);
    }

    private ResultActions perform(MockHttpServletRequestBuilder request, String token) throws Exception {
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }
}
