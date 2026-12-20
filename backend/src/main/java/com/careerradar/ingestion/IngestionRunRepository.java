package com.careerradar.ingestion;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class IngestionRunRepository {
    private final JdbcTemplate jdbc;

    IngestionRunRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    Optional<UUID> tryStart(UUID sourceId, Instant startedAt) {
        UUID id = UUID.randomUUID();
        return jdbc.query("""
                INSERT INTO ingestion_runs (id, source_id, started_at, status)
                VALUES (?, ?, ?, 'RUNNING')
                ON CONFLICT (source_id) WHERE status = 'RUNNING' DO NOTHING
                RETURNING id
                """, (row, index) -> row.getObject("id", UUID.class), id, sourceId,
                startedAt.atOffset(ZoneOffset.UTC)).stream().findFirst();
    }

    void recordAttempt(UUID id, boolean retry) {
        int changed = jdbc.update("""
                UPDATE ingestion_runs SET attempt_count = attempt_count + 1,
                    retry_count = retry_count + ? WHERE id = ? AND status = 'RUNNING'
                """, retry ? 1 : 0, id);
        requireActive(changed);
    }

    void recordFetched(UUID id, int fetched) {
        requireActive(jdbc.update("UPDATE ingestion_runs SET fetched_count = ? WHERE id = ? AND status = 'RUNNING'",
                fetched, id));
    }

    IngestionRun finish(UUID id, Instant finishedAt, IngestionStatus status,
                        int fetched, int accepted, int rejected, IngestionError error) {
        OffsetDateTime now = finishedAt.atOffset(ZoneOffset.UTC);
        int changed = jdbc.update("""
                UPDATE ingestion_runs SET finished_at = GREATEST(started_at, ?),
                    duration_ms = GREATEST(0, (EXTRACT(EPOCH FROM (? - started_at)) * 1000)::BIGINT),
                    status = ?, fetched_count = GREATEST(fetched_count, ?), accepted_count = ?, rejected_count = ?, error_code = ?
                WHERE id = ? AND status = 'RUNNING'
                """, now, now, status.name(), fetched, accepted, rejected, error == null ? null : error.name(), id);
        requireActive(changed);
        return jdbc.queryForObject("SELECT * FROM ingestion_runs WHERE id = ?", this::map, id);
    }

    List<IngestionRun> recoverRunning(UUID sourceId, Instant recoveredAt, IngestionError error) {
        OffsetDateTime now = recoveredAt.atOffset(ZoneOffset.UTC);
        return jdbc.query("""
                UPDATE ingestion_runs SET finished_at = GREATEST(started_at, ?),
                    duration_ms = GREATEST(0, (EXTRACT(EPOCH FROM (? - started_at)) * 1000)::BIGINT),
                    status = 'FAILED', error_code = ?
                WHERE source_id = ? AND status = 'RUNNING'
                RETURNING *
                """, this::map, now, now, error.name(), sourceId);
    }

    List<IngestionRun> findBySource(UUID sourceId) {
        return jdbc.query("SELECT * FROM ingestion_runs WHERE source_id = ? ORDER BY started_at DESC, id DESC",
                this::map, sourceId);
    }

    private void requireActive(int changed) {
        if (changed != 1) {
            throw new IngestionException(IngestionError.LEASE_LOST);
        }
    }

    private IngestionRun map(ResultSet row, int index) throws SQLException {
        var finished = row.getObject("finished_at", OffsetDateTime.class);
        String error = row.getString("error_code");
        return new IngestionRun(row.getObject("id", UUID.class), row.getObject("source_id", UUID.class),
                row.getObject("started_at", OffsetDateTime.class).toInstant(),
                finished == null ? null : finished.toInstant(),
                IngestionStatus.valueOf(row.getString("status")), row.getInt("fetched_count"),
                row.getInt("accepted_count"), row.getInt("rejected_count"),
                error == null ? null : IngestionError.valueOf(error),
                row.getInt("attempt_count"), row.getInt("retry_count"), row.getObject("duration_ms", Long.class));
    }
}
