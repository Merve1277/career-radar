package com.careerradar.catalog;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class JobRepository {
    private final JdbcTemplate jdbc;

    JobRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    Optional<Job> find(UUID id) {
        return jdbc.query("SELECT * FROM jobs WHERE id = ?", this::map, id).stream().findFirst();
    }

    UUID findOrCreate(boolean demo, String key, OffsetDateTime now) {
        UUID id = UUID.randomUUID();
        List<UUID> result = jdbc.query("""
                INSERT INTO jobs (id, is_demo, dedup_key, first_published_at, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT (is_demo, dedup_key) DO NOTHING
                RETURNING id
                """, (row, index) -> row.getObject("id", UUID.class), id, demo, key, now, now, now);
        if (!result.isEmpty()) {
            return result.get(0);
        }
        return jdbc.queryForObject("SELECT id FROM jobs WHERE is_demo = ? AND dedup_key = ?",
                UUID.class, demo, key);
    }

    void refreshClosure(UUID id, OffsetDateTime now) {
        jdbc.update("""
                UPDATE jobs j SET closed_at = CASE WHEN EXISTS (
                    SELECT 1 FROM listings l WHERE l.job_id = j.id AND l.active
                ) THEN NULL ELSE COALESCE(j.closed_at, ?) END, updated_at = ?
                WHERE j.id = ?
                """, now, now, id);
    }

    long count(boolean demo) {
        return jdbc.queryForObject("SELECT count(*) FROM jobs WHERE is_demo = ?", Long.class, demo);
    }

    private Job map(ResultSet row, int rowNum) throws SQLException {
        var closed = row.getObject("closed_at", OffsetDateTime.class);
        return new Job(row.getObject("id", UUID.class), row.getBoolean("is_demo"),
                row.getString("dedup_key"), row.getObject("first_published_at", OffsetDateTime.class).toInstant(),
                closed == null ? null : closed.toInstant());
    }
}
