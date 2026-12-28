package com.brackethub.tournament.repository;

import com.brackethub.tournament.entity.Match;
import com.brackethub.tournament.entity.MatchSlot;
import com.brackethub.tournament.entity.MatchStatus;
import com.brackethub.tournament.format.MatchPlan;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class MatchRepository {

    private static final String SELECT_MATCH = """
            SELECT match_id, tournament_id, round_number, match_number, team_a_id, team_b_id, score_a, score_b,
            status, next_match_id, next_match_slot, scheduled_at, confirmed_at
            FROM matches
            """;

    private final JdbcClient jdbcClient;

    public MatchRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public List<Match> findByTournamentId(long tournamentId) {
        return jdbcClient.sql(SELECT_MATCH + " WHERE tournament_id = :tournamentId"
                        + " ORDER BY round_number, match_number")
                .param("tournamentId", tournamentId)
                .query(MatchRepository::mapMatch)
                .list();
    }

    public long insert(long tournamentId, MatchPlan plan, Long nextMatchId) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcClient.sql("""
                        INSERT INTO matches (tournament_id, round_number, match_number, team_a_id, team_b_id,
                                             status, next_match_id, next_match_slot)
                        VALUES (:tournamentId, :roundNumber, :matchNumber, :teamAId, :teamBId,
                                :status, :nextMatchId, :nextMatchSlot)
                        """)
                .param("tournamentId", tournamentId)
                .param("roundNumber", plan.position().roundNumber())
                .param("matchNumber", plan.position().matchNumber())
                .param("teamAId", plan.teamAId())
                .param("teamBId", plan.teamBId())
                .param("status", plan.initialStatus().name())
                .param("nextMatchId", nextMatchId)
                .param("nextMatchSlot", plan.nextSlot() == null ? null : plan.nextSlot().name())
                .update(keyHolder, "match_id");
        return Objects.requireNonNull(keyHolder.getKeyAs(Long.class));
    }

    private static Match mapMatch(ResultSet rs, int rowNum) throws SQLException {
        String nextMatchSlot = rs.getString("next_match_slot");
        return new Match(
                rs.getLong("match_id"),
                rs.getLong("tournament_id"),
                rs.getInt("round_number"),
                rs.getInt("match_number"),
                rs.getObject("team_a_id", Long.class),
                rs.getObject("team_b_id", Long.class),
                rs.getObject("score_a", Integer.class),
                rs.getObject("score_b", Integer.class),
                MatchStatus.valueOf(rs.getString("status")),
                rs.getObject("next_match_id", Long.class),
                nextMatchSlot == null ? null : MatchSlot.valueOf(nextMatchSlot),
                rs.getObject("scheduled_at", OffsetDateTime.class),
                rs.getObject("confirmed_at", OffsetDateTime.class)
        );
    }
}
