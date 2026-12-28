package com.brackethub.team.repository;

import com.brackethub.team.entity.Team;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class TeamRepository {

    private static final String SELECT_TEAM =
            "SELECT team_id, sport_id, name, description, created_at, archived_at FROM teams";

    private final JdbcClient jdbcClient;

    public TeamRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public Optional<Team> findById(long teamId) {
        return jdbcClient.sql(SELECT_TEAM + " WHERE team_id = :teamId")
                .param("teamId", teamId)
                .query(TeamRepository::mapTeam)
                .optional();
    }

    public Optional<Team> lockById(long teamId) {
        return jdbcClient.sql(SELECT_TEAM + " WHERE team_id = :teamId FOR UPDATE")
                .param("teamId", teamId)
                .query(TeamRepository::mapTeam)
                .optional();
    }

    public List<Team> findAllByIds(Collection<Long> teamIds) {
        if (teamIds.isEmpty()) {
            return List.of();
        }
        return jdbcClient.sql(SELECT_TEAM + " WHERE team_id IN (:teamIds)")
                .param("teamIds", teamIds)
                .query(TeamRepository::mapTeam)
                .list();
    }

    public List<Team> lockAllByIds(Collection<Long> teamIds) {
        if (teamIds.isEmpty()) {
            return List.of();
        }
        return jdbcClient.sql(SELECT_TEAM + " WHERE team_id IN (:teamIds) ORDER BY team_id FOR UPDATE")
                .param("teamIds", teamIds)
                .query(TeamRepository::mapTeam)
                .list();
    }

    public boolean existsActiveTeamOfUserInSport(long userId, long sportId) {
        return jdbcClient.sql("""
                        SELECT COUNT(*)
                        FROM teams t
                        JOIN team_members m ON m.team_id = t.team_id
                        WHERE m.user_id = :userId AND t.sport_id = :sportId AND t.archived_at IS NULL
                        """)
                .param("userId", userId)
                .param("sportId", sportId)
                .query(Long.class)
                .single() > 0;
    }

    public boolean existsByName(long sportId, String name) {
        return jdbcClient.sql("SELECT COUNT(*) FROM teams WHERE sport_id = :sportId AND lower(name) = lower(:name)")
                .param("sportId", sportId)
                .param("name", name)
                .query(Long.class)
                .single() > 0;
    }

    public boolean existsByNameForOtherTeam(long sportId, String name, long teamId) {
        return jdbcClient.sql("""
                        SELECT COUNT(*) FROM teams
                        WHERE sport_id = :sportId AND lower(name) = lower(:name) AND team_id <> :teamId
                        """)
                .param("sportId", sportId)
                .param("name", name)
                .param("teamId", teamId)
                .query(Long.class)
                .single() > 0;
    }

    public long insert(long sportId, String name, String description) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcClient.sql("INSERT INTO teams (sport_id, name, description) VALUES (:sportId, :name, :description)")
                .param("sportId", sportId)
                .param("name", name)
                .param("description", description)
                .update(keyHolder, "team_id");
        return Objects.requireNonNull(keyHolder.getKeyAs(Long.class));
    }

    public void update(long teamId, String name, String description) {
        jdbcClient.sql("UPDATE teams SET name = :name, description = :description WHERE team_id = :teamId")
                .param("name", name)
                .param("description", description)
                .param("teamId", teamId)
                .update();
    }

    public void archive(long teamId) {
        jdbcClient.sql("UPDATE teams SET archived_at = CURRENT_TIMESTAMP WHERE team_id = :teamId")
                .param("teamId", teamId)
                .update();
    }

    public void delete(long teamId) {
        jdbcClient.sql("DELETE FROM teams WHERE team_id = :teamId")
                .param("teamId", teamId)
                .update();
    }

    private static Team mapTeam(ResultSet rs, int rowNum) throws SQLException {
        return new Team(
                rs.getLong("team_id"),
                rs.getLong("sport_id"),
                rs.getString("name"),
                rs.getString("description"),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("archived_at", OffsetDateTime.class)
        );
    }
}
