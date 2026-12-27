package com.brackethub.team.repository;

import com.brackethub.team.entity.TeamMember;
import com.brackethub.team.entity.TeamRole;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class TeamMemberRepository {

    private static final String SELECT_MEMBER = "SELECT team_id, user_id, role, joined_at FROM team_members";

    private final JdbcClient jdbcClient;

    public TeamMemberRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public List<TeamMember> findByTeamId(long teamId) {
        return jdbcClient.sql(SELECT_MEMBER + " WHERE team_id = :teamId"
                        + " ORDER BY CASE WHEN role = 'CAPTAIN' THEN 0 ELSE 1 END, joined_at, user_id")
                .param("teamId", teamId)
                .query(TeamMemberRepository::mapMember)
                .list();
    }

    public List<TeamMember> findByTeamIds(Collection<Long> teamIds) {
        if (teamIds.isEmpty()) {
            return List.of();
        }
        return jdbcClient.sql(SELECT_MEMBER + " WHERE team_id IN (:teamIds)")
                .param("teamIds", teamIds)
                .query(TeamMemberRepository::mapMember)
                .list();
    }

    public List<TeamMember> findByUserId(long userId) {
        return jdbcClient.sql(SELECT_MEMBER + " WHERE user_id = :userId")
                .param("userId", userId)
                .query(TeamMemberRepository::mapMember)
                .list();
    }

    public Optional<TeamMember> find(long teamId, long userId) {
        return jdbcClient.sql(SELECT_MEMBER + " WHERE team_id = :teamId AND user_id = :userId")
                .param("teamId", teamId)
                .param("userId", userId)
                .query(TeamMemberRepository::mapMember)
                .optional();
    }

    public void insert(long teamId, long userId, TeamRole role) {
        jdbcClient.sql("INSERT INTO team_members (team_id, user_id, role) VALUES (:teamId, :userId, :role)")
                .param("teamId", teamId)
                .param("userId", userId)
                .param("role", role.name())
                .update();
    }

    public void updateRole(long teamId, long userId, TeamRole role) {
        jdbcClient.sql("UPDATE team_members SET role = :role WHERE team_id = :teamId AND user_id = :userId")
                .param("role", role.name())
                .param("teamId", teamId)
                .param("userId", userId)
                .update();
    }

    public void delete(long teamId, long userId) {
        jdbcClient.sql("DELETE FROM team_members WHERE team_id = :teamId AND user_id = :userId")
                .param("teamId", teamId)
                .param("userId", userId)
                .update();
    }

    private static TeamMember mapMember(ResultSet rs, int rowNum) throws SQLException {
        return new TeamMember(
                rs.getLong("team_id"),
                rs.getLong("user_id"),
                TeamRole.valueOf(rs.getString("role")),
                rs.getObject("joined_at", OffsetDateTime.class)
        );
    }
}
