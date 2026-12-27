package com.brackethub.tournament.repository;

import com.brackethub.tournament.api.TournamentFormat;
import com.brackethub.tournament.api.TournamentStatus;
import com.brackethub.tournament.entity.Tournament;
import com.brackethub.tournament.entity.TournamentSettings;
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
public class TournamentRepository {

    private static final String SELECT_TOURNAMENT = """
            SELECT tournament_id, organizer_id, sport_id, name, description, format, capacity,
            min_team_size, max_team_size, registration_deadline, planned_start_at, status, created_at
            FROM tournaments
            """;

    private final JdbcClient jdbcClient;

    public TournamentRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public Optional<Tournament> findById(long tournamentId) {
        return jdbcClient.sql(SELECT_TOURNAMENT + " WHERE tournament_id = :tournamentId")
                .param("tournamentId", tournamentId)
                .query(TournamentRepository::mapTournament)
                .optional();
    }

    public Optional<Tournament> lockById(long tournamentId) {
        return jdbcClient.sql(SELECT_TOURNAMENT + " WHERE tournament_id = :tournamentId FOR UPDATE")
                .param("tournamentId", tournamentId)
                .query(TournamentRepository::mapTournament)
                .optional();
    }

    public List<Tournament> findAllByIds(Collection<Long> tournamentIds) {
        if (tournamentIds.isEmpty()) {
            return List.of();
        }
        return jdbcClient.sql(SELECT_TOURNAMENT + " WHERE tournament_id IN (:tournamentIds)")
                .param("tournamentIds", tournamentIds)
                .query(TournamentRepository::mapTournament)
                .list();
    }

    public List<Tournament> findPublished(Long sportId, TournamentStatus status) {
        return jdbcClient.sql(SELECT_TOURNAMENT + """
                        WHERE status <> 'DRAFT'
                          AND (CAST(:sportId AS BIGINT) IS NULL OR sport_id = :sportId)
                          AND (CAST(:status AS TEXT) IS NULL OR status = :status)
                        ORDER BY planned_start_at DESC, tournament_id DESC
                        """)
                .param("sportId", sportId)
                .param("status", status == null ? null : status.name())
                .query(TournamentRepository::mapTournament)
                .list();
    }

    public List<Tournament> findByOrganizerId(long organizerId) {
        return jdbcClient.sql(SELECT_TOURNAMENT + " WHERE organizer_id = :organizerId"
                        + " ORDER BY created_at DESC, tournament_id DESC")
                .param("organizerId", organizerId)
                .query(TournamentRepository::mapTournament)
                .list();
    }

    public long insert(long organizerId, TournamentSettings settings) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcClient.sql("""
                        INSERT INTO tournaments (organizer_id, sport_id, name, description, format, capacity,
                                                 min_team_size, max_team_size, registration_deadline, planned_start_at)
                        VALUES (:organizerId, :sportId, :name, :description, :format, :capacity,
                                :minTeamSize, :maxTeamSize, :registrationDeadline, :plannedStartAt)
                        """)
                .param("organizerId", organizerId)
                .param("sportId", settings.sportId())
                .param("name", settings.name())
                .param("description", settings.description())
                .param("format", settings.format().name())
                .param("capacity", settings.capacity())
                .param("minTeamSize", settings.minTeamSize())
                .param("maxTeamSize", settings.maxTeamSize())
                .param("registrationDeadline", settings.registrationDeadline())
                .param("plannedStartAt", settings.plannedStartAt())
                .update(keyHolder, "tournament_id");
        return Objects.requireNonNull(keyHolder.getKeyAs(Long.class));
    }

    public void update(long tournamentId, TournamentSettings settings) {
        jdbcClient.sql("""
                        UPDATE tournaments
                        SET sport_id = :sportId, name = :name, description = :description, format = :format,
                            capacity = :capacity, min_team_size = :minTeamSize, max_team_size = :maxTeamSize,
                            registration_deadline = :registrationDeadline, planned_start_at = :plannedStartAt
                        WHERE tournament_id = :tournamentId
                        """)
                .param("sportId", settings.sportId())
                .param("name", settings.name())
                .param("description", settings.description())
                .param("format", settings.format().name())
                .param("capacity", settings.capacity())
                .param("minTeamSize", settings.minTeamSize())
                .param("maxTeamSize", settings.maxTeamSize())
                .param("registrationDeadline", settings.registrationDeadline())
                .param("plannedStartAt", settings.plannedStartAt())
                .param("tournamentId", tournamentId)
                .update();
    }

    public void updateDetails(long tournamentId, String description, OffsetDateTime plannedStartAt) {
        jdbcClient.sql("""
                        UPDATE tournaments SET description = :description, planned_start_at = :plannedStartAt
                        WHERE tournament_id = :tournamentId
                        """)
                .param("description", description)
                .param("plannedStartAt", plannedStartAt)
                .param("tournamentId", tournamentId)
                .update();
    }

    public void updateStatus(long tournamentId, TournamentStatus status) {
        jdbcClient.sql("UPDATE tournaments SET status = :status WHERE tournament_id = :tournamentId")
                .param("status", status.name())
                .param("tournamentId", tournamentId)
                .update();
    }

    public void delete(long tournamentId) {
        jdbcClient.sql("DELETE FROM tournaments WHERE tournament_id = :tournamentId")
                .param("tournamentId", tournamentId)
                .update();
    }

    private static Tournament mapTournament(ResultSet rs, int rowNum) throws SQLException {
        return new Tournament(
                rs.getLong("tournament_id"),
                rs.getLong("organizer_id"),
                rs.getLong("sport_id"),
                rs.getString("name"),
                rs.getString("description"),
                TournamentFormat.valueOf(rs.getString("format")),
                rs.getInt("capacity"),
                rs.getInt("min_team_size"),
                rs.getInt("max_team_size"),
                rs.getObject("registration_deadline", OffsetDateTime.class),
                rs.getObject("planned_start_at", OffsetDateTime.class),
                TournamentStatus.valueOf(rs.getString("status")),
                rs.getObject("created_at", OffsetDateTime.class)
        );
    }
}
