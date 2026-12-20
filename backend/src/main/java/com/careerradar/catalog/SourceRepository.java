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
class SourceRepository {
    private final JdbcTemplate jdbc;

    SourceRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    List<JobSource> findAll() {
        return jdbc.query("SELECT * FROM sources ORDER BY code", this::map);
    }

    Optional<JobSource> findByCode(String code) {
        return jdbc.query("SELECT * FROM sources WHERE code = ?", this::map, code).stream().findFirst();
    }

    Optional<JobSource> lockById(UUID id) {
        return jdbc.query("SELECT * FROM sources WHERE id = ? FOR UPDATE", this::map, id)
                .stream().findFirst();
    }

    void recordSuccess(UUID id, OffsetDateTime now) {
        jdbc.update("UPDATE sources SET last_success_at = ?, updated_at = ? WHERE id = ?", now, now, id);
    }

    private JobSource map(ResultSet row, int rowNum) throws SQLException {
        var lastSuccess = row.getObject("last_success_at", OffsetDateTime.class);
        return new JobSource(row.getObject("id", UUID.class), row.getString("code"),
                row.getString("name"), SourceKind.valueOf(row.getString("kind")),
                row.getString("official_url"), SourceStatus.valueOf(row.getString("status")),
                row.getBoolean("is_demo"), row.getBoolean("enabled"), row.getString("permission_ref"),
                row.getObject("researched_at", java.time.LocalDate.class),
                row.getObject("review_at", java.time.LocalDate.class),
                lastSuccess == null ? null : lastSuccess.toInstant(),
                row.getBoolean("scheduled_enabled"), row.getInt("interval_minutes"));
    }
}
