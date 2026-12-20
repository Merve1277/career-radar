package com.careerradar.catalog;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class ListingRepository {
    private final JdbcTemplate jdbc;

    ListingRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    Optional<JobListing> find(UUID sourceId, String externalId) {
        return jdbc.query("SELECT * FROM listings WHERE source_id = ? AND external_id = ?",
                this::map, sourceId, externalId).stream().findFirst();
    }

    void upsert(JobSource source, UUID jobId, UUID runId, NormalizedJob job, OffsetDateTime now) {
        boolean active = job.expiresAt() == null || job.expiresAt().isAfter(now.toInstant());
        jdbc.update(connection -> {
            var statement = connection.prepareStatement("""
                    INSERT INTO listings (id, source_id, external_id, job_id, is_demo,
                        last_seen_run_id, last_seen_at, active, title, company, normalized_title,
                        normalized_company, city_code, level, work_mode, skills, posted_at, expires_at,
                        created_at, updated_at, employment_type)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    ON CONFLICT (source_id, external_id) DO UPDATE SET
                        last_seen_run_id = EXCLUDED.last_seen_run_id, last_seen_at = EXCLUDED.last_seen_at,
                        missing_count = 0, active = EXCLUDED.active, title = EXCLUDED.title,
                        company = EXCLUDED.company, normalized_title = EXCLUDED.normalized_title,
                        normalized_company = EXCLUDED.normalized_company, city_code = EXCLUDED.city_code,
                        employment_type = EXCLUDED.employment_type, level = EXCLUDED.level, work_mode = EXCLUDED.work_mode, skills = EXCLUDED.skills,
                        posted_at = EXCLUDED.posted_at, expires_at = EXCLUDED.expires_at, updated_at = EXCLUDED.updated_at
                    """);
            statement.setObject(1, UUID.randomUUID());
            statement.setObject(2, source.id());
            statement.setString(3, job.externalId());
            statement.setObject(4, jobId);
            statement.setBoolean(5, source.demo());
            statement.setObject(6, runId);
            statement.setObject(7, now);
            statement.setBoolean(8, active);
            statement.setString(9, job.title());
            statement.setString(10, job.company());
            statement.setString(11, job.normalizedTitle());
            statement.setString(12, job.normalizedCompany());
            statement.setString(13, job.cityCode());
            statement.setString(14, job.level() == null ? null : job.level().name());
            statement.setString(15, job.workMode() == null ? null : job.workMode().name());
            statement.setArray(16, connection.createArrayOf("text", job.skills().toArray(String[]::new)));
            statement.setObject(17, timestamp(job.postedAt()));
            statement.setObject(18, timestamp(job.expiresAt()));
            statement.setObject(19, now);
            statement.setObject(20, now);
            statement.setString(21, job.employmentType() == null ? null : job.employmentType().name());
            return statement;
        });
    }

    List<UUID> markMissing(UUID sourceId, UUID runId, OffsetDateTime now) {
        return jdbc.query("""
                UPDATE listings SET missing_count = missing_count + 1,
                    active = missing_count + 1 < 2, updated_at = ?
                WHERE source_id = ? AND active AND last_seen_run_id IS DISTINCT FROM ?
                RETURNING job_id
                """, (row, index) -> row.getObject("job_id", UUID.class), now, sourceId, runId);
    }

    List<UUID> closeExpired(UUID sourceId, OffsetDateTime now) {
        return jdbc.query("""
                UPDATE listings SET active = FALSE, updated_at = ?
                WHERE source_id = ? AND active AND expires_at <= ?
                RETURNING job_id
                """, (row, index) -> row.getObject("job_id", UUID.class), now, sourceId, now);
    }

    private OffsetDateTime timestamp(Instant time) {
        return time == null ? null : time.atOffset(ZoneOffset.UTC);
    }

    private JobListing map(ResultSet row, int rowNum) throws SQLException {
        String level = row.getString("level");
        String workMode = row.getString("work_mode");
        var array = row.getArray("skills");
        List<String> skills;
        try {
            skills = Arrays.asList((String[]) array.getArray());
        } finally {
            array.free();
        }
        return new JobListing(row.getObject("id", UUID.class), row.getObject("source_id", UUID.class),
                row.getString("external_id"), row.getObject("job_id", UUID.class), row.getBoolean("is_demo"),
                row.getString("title"), row.getString("company"), row.getString("city_code"),
                level == null ? null : JobLevel.valueOf(level), workMode == null ? null : WorkMode.valueOf(workMode),
                skills, row.getString("apply_url"), instant(row, "posted_at"), instant(row, "expires_at"),
                row.getBoolean("active"), row.getInt("missing_count"), instant(row, "last_seen_at"));
    }

    private Instant instant(ResultSet row, String column) throws SQLException {
        var value = row.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }
}
