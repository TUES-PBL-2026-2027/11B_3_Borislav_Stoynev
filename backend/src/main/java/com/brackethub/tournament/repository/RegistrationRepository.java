package com.brackethub.tournament.repository;

import com.brackethub.tournament.api.TournamentStatus;
import com.brackethub.tournament.entity.Registration;
import com.brackethub.tournament.entity.RegistrationStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class RegistrationRepository {

    private static final String SELECT_REGISTRATION =
            "SELECT tournament_id, team_id, status, registered_at, reviewed_at FROM tournament_registrations";

    private final JdbcClient jdbcClient;

    public RegistrationRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public Optional<Registration> find(long tournamentId, long teamId) {
        return jdbcClient.sql(SELECT_REGISTRATION + " WHERE tournament_id = :tournamentId AND team_id = :teamId")
                .param("tournamentId", tournamentId)
                .param("teamId", teamId)
                .query(RegistrationRepository::mapRegistration)
                .optional();
    }

    public List<Registration> findByTournamentId(long tournamentId) {
        return jdbcClient.sql(SELECT_REGISTRATION + " WHERE tournament_id = :tournamentId"
                        + " ORDER BY registered_at, team_id")
                .param("tournamentId", tournamentId)
                .query(RegistrationRepository::mapRegistration)
                .list();
    }

    public List<Registration> findByTeamId(long teamId) {
        return jdbcClient.sql(SELECT_REGISTRATION + " WHERE team_id = :teamId"
                        + " ORDER BY registered_at DESC, tournament_id DESC")
                .param("teamId", teamId)
                .query(RegistrationRepository::mapRegistration)
                .list();
    }

    public boolean existsByTeamId(long teamId) {
        return jdbcClient.sql("SELECT COUNT(*) FROM tournament_registrations WHERE team_id = :teamId")
                .param("teamId", teamId)
                .query(Long.class)
                .single() > 0;
    }

    public boolean existsActiveByTeamId(long teamId, TournamentStatus tournamentStatus) {
        return jdbcClient.sql("""
                        SELECT COUNT(*)
                        FROM tournament_registrations r
                        JOIN tournaments t ON t.tournament_id = r.tournament_id
                        WHERE r.team_id = :teamId
                          AND r.status IN ('PENDING', 'APPROVED')
                          AND t.status = :tournamentStatus
                        """)
                .param("teamId", teamId)
                .param("tournamentStatus", tournamentStatus.name())
                .query(Long.class)
                .single() > 0;
    }

    public Map<Long, Integer> countApprovedByTournamentIds(Collection<Long> tournamentIds) {
        if (tournamentIds.isEmpty()) {
            return Map.of();
        }
        return jdbcClient.sql("""
                        SELECT tournament_id, COUNT(*) AS approved_count
                        FROM tournament_registrations
                        WHERE tournament_id IN (:tournamentIds) AND status = 'APPROVED'
                        GROUP BY tournament_id
                        """)
                .param("tournamentIds", tournamentIds)
                .query((rs, rowNum) -> Map.entry(rs.getLong("tournament_id"), rs.getInt("approved_count")))
                .list()
                .stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    public void insert(long tournamentId, long teamId) {
        jdbcClient.sql("""
                        INSERT INTO tournament_registrations (tournament_id, team_id, status)
                        VALUES (:tournamentId, :teamId, 'PENDING')
                        """)
                .param("tournamentId", tournamentId)
                .param("teamId", teamId)
                .update();
    }

    public void resubmit(long tournamentId, long teamId) {
        jdbcClient.sql("""
                        UPDATE tournament_registrations
                        SET status = 'PENDING', registered_at = CURRENT_TIMESTAMP, reviewed_at = NULL
                        WHERE tournament_id = :tournamentId AND team_id = :teamId
                        """)
                .param("tournamentId", tournamentId)
                .param("teamId", teamId)
                .update();
    }

    public void review(long tournamentId, long teamId, RegistrationStatus status) {
        jdbcClient.sql("""
                        UPDATE tournament_registrations
                        SET status = :status, reviewed_at = CURRENT_TIMESTAMP
                        WHERE tournament_id = :tournamentId AND team_id = :teamId
                        """)
                .param("status", status.name())
                .param("tournamentId", tournamentId)
                .param("teamId", teamId)
                .update();
    }

    public void rejectAllPending(long tournamentId) {
        jdbcClient.sql("""
                        UPDATE tournament_registrations
                        SET status = 'REJECTED', reviewed_at = CURRENT_TIMESTAMP
                        WHERE tournament_id = :tournamentId AND status = 'PENDING'
                        """)
                .param("tournamentId", tournamentId)
                .update();
    }

    public void withdraw(long tournamentId, long teamId) {
        jdbcClient.sql("""
                        UPDATE tournament_registrations SET status = 'WITHDRAWN'
                        WHERE tournament_id = :tournamentId AND team_id = :teamId
                        """)
                .param("tournamentId", tournamentId)
                .param("teamId", teamId)
                .update();
    }

    private static Registration mapRegistration(ResultSet rs, int rowNum) throws SQLException {
        return new Registration(
                rs.getLong("tournament_id"),
                rs.getLong("team_id"),
                RegistrationStatus.valueOf(rs.getString("status")),
                rs.getObject("registered_at", OffsetDateTime.class),
                rs.getObject("reviewed_at", OffsetDateTime.class)
        );
    }
}
