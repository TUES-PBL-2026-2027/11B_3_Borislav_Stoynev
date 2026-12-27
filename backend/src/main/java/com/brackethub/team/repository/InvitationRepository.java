package com.brackethub.team.repository;

import com.brackethub.team.entity.Invitation;
import com.brackethub.team.entity.InvitationStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class InvitationRepository {

    private static final String SELECT_INVITATION = """
            SELECT invitation_id, team_id, invited_user_id, invited_by_user_id, status, created_at, responded_at
            FROM team_invitations
            """;

    private final JdbcClient jdbcClient;

    public InvitationRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public Optional<Invitation> findById(long invitationId) {
        return jdbcClient.sql(SELECT_INVITATION + " WHERE invitation_id = :invitationId")
                .param("invitationId", invitationId)
                .query(InvitationRepository::mapInvitation)
                .optional();
    }

    public List<Invitation> findPendingByInvitedUserId(long userId) {
        return jdbcClient.sql(SELECT_INVITATION + " WHERE invited_user_id = :userId AND status = 'PENDING'"
                        + " ORDER BY created_at DESC, invitation_id DESC")
                .param("userId", userId)
                .query(InvitationRepository::mapInvitation)
                .list();
    }

    public List<Invitation> findPendingByTeamId(long teamId) {
        return jdbcClient.sql(SELECT_INVITATION + " WHERE team_id = :teamId AND status = 'PENDING'"
                        + " ORDER BY created_at DESC, invitation_id DESC")
                .param("teamId", teamId)
                .query(InvitationRepository::mapInvitation)
                .list();
    }

    public boolean existsPending(long teamId, long userId) {
        return jdbcClient.sql("""
                        SELECT COUNT(*) FROM team_invitations
                        WHERE team_id = :teamId AND invited_user_id = :userId AND status = 'PENDING'
                        """)
                .param("teamId", teamId)
                .param("userId", userId)
                .query(Long.class)
                .single() > 0;
    }

    public long insert(long teamId, long invitedUserId, long invitedByUserId) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcClient.sql("""
                        INSERT INTO team_invitations (team_id, invited_user_id, invited_by_user_id, status)
                        VALUES (:teamId, :invitedUserId, :invitedByUserId, 'PENDING')
                        """)
                .param("teamId", teamId)
                .param("invitedUserId", invitedUserId)
                .param("invitedByUserId", invitedByUserId)
                .update(keyHolder, "invitation_id");
        return Objects.requireNonNull(keyHolder.getKeyAs(Long.class));
    }

    public int answerPending(long invitationId, InvitationStatus status) {
        return jdbcClient.sql("""
                        UPDATE team_invitations
                        SET status = :status, responded_at = CURRENT_TIMESTAMP
                        WHERE invitation_id = :invitationId AND status = 'PENDING'
                        """)
                .param("status", status.name())
                .param("invitationId", invitationId)
                .update();
    }

    public void rejectAllPending(long teamId) {
        jdbcClient.sql("""
                        UPDATE team_invitations
                        SET status = 'REJECTED', responded_at = CURRENT_TIMESTAMP
                        WHERE team_id = :teamId AND status = 'PENDING'
                        """)
                .param("teamId", teamId)
                .update();
    }

    private static Invitation mapInvitation(ResultSet rs, int rowNum) throws SQLException {
        return new Invitation(
                rs.getLong("invitation_id"),
                rs.getLong("team_id"),
                rs.getLong("invited_user_id"),
                rs.getLong("invited_by_user_id"),
                InvitationStatus.valueOf(rs.getString("status")),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("responded_at", OffsetDateTime.class)
        );
    }
}
