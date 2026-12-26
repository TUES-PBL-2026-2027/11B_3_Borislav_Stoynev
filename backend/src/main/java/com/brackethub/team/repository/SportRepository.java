package com.brackethub.team.repository;

import com.brackethub.team.entity.Sport;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class SportRepository {

    private final JdbcClient jdbcClient;

    public SportRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public List<Sport> findAll() {
        return jdbcClient.sql("SELECT sport_id, name FROM sports ORDER BY lower(name)")
                .query(SportRepository::mapSport)
                .list();
    }

    public Optional<Sport> findById(long sportId) {
        return jdbcClient.sql("SELECT sport_id, name FROM sports WHERE sport_id = :sportId")
                .param("sportId", sportId)
                .query(SportRepository::mapSport)
                .optional();
    }

    public boolean existsByName(String name) {
        return jdbcClient.sql("SELECT COUNT(*) FROM sports WHERE lower(name) = lower(:name)")
                .param("name", name)
                .query(Long.class)
                .single() > 0;
    }

    public boolean existsByNameForOtherSport(String name, long sportId) {
        return jdbcClient.sql("SELECT COUNT(*) FROM sports WHERE lower(name) = lower(:name) AND sport_id <> :sportId")
                .param("name", name)
                .param("sportId", sportId)
                .query(Long.class)
                .single() > 0;
    }

    public long insert(String name) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcClient.sql("INSERT INTO sports (name) VALUES (:name)")
                .param("name", name)
                .update(keyHolder, "sport_id");
        return Objects.requireNonNull(keyHolder.getKeyAs(Long.class));
    }

    public void updateName(long sportId, String name) {
        jdbcClient.sql("UPDATE sports SET name = :name WHERE sport_id = :sportId")
                .param("name", name)
                .param("sportId", sportId)
                .update();
    }

    public void delete(long sportId) {
        jdbcClient.sql("DELETE FROM sports WHERE sport_id = :sportId")
                .param("sportId", sportId)
                .update();
    }

    private static Sport mapSport(ResultSet rs, int rowNum) throws SQLException {
        return new Sport(
                rs.getLong("sport_id"),
                rs.getString("name")
        );
    }
}
