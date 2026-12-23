package com.careerradar.ingestion;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class IngestionLeaseRepository {
    private final JdbcTemplate jdbc;

    IngestionLeaseRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    IngestionLeaseState lockOrCreate(UUID sourceId) {
        jdbc.update("INSERT INTO ingestion_source_state (source_id) VALUES (?) ON CONFLICT DO NOTHING", sourceId);
        return lock(sourceId);
    }

    IngestionLeaseState lock(UUID sourceId) {
        // Read the clock after taking the row lock, since time can pass while waiting for ownership.
        jdbc.queryForObject("SELECT source_id FROM ingestion_source_state WHERE source_id = ? FOR UPDATE",
                UUID.class, sourceId);
        return jdbc.queryForObject("SELECT *, clock_timestamp() AS db_now FROM ingestion_source_state WHERE source_id = ?",
                this::map, sourceId);
    }

    List<UUID> lockExpired() {
        return jdbc.query("""
                SELECT source_id FROM ingestion_source_state
                WHERE lease_token IS NOT NULL AND lease_until <= clock_timestamp()
                ORDER BY lease_until LIMIT 100 FOR UPDATE SKIP LOCKED
                """, (row, index) -> row.getObject("source_id", UUID.class));
    }

    void assign(IngestionLease lease, Instant until) {
        jdbc.update("UPDATE ingestion_source_state SET lease_token = ?, lease_until = ? WHERE source_id = ?",
                lease.runId(), timestamp(until), lease.sourceId());
    }

    void renew(IngestionLease lease, Instant until) {
        jdbc.update("UPDATE ingestion_source_state SET lease_until = ? WHERE source_id = ? AND lease_token = ?",
                timestamp(until), lease.sourceId(), lease.runId());
    }

    void reserveSlot(UUID sourceId) {
        if (jdbc.update("""
            UPDATE ingestion_source_state SET last_request_at=clock_timestamp()
            WHERE source_id=? AND (last_request_at IS NULL OR last_request_at <= clock_timestamp()-interval '60 seconds')
            """, sourceId) != 1) throw new IngestionException(IngestionError.NOT_DUE);
    }

    void reserve(IngestionLease lease, LocalDate date, int attempts, Instant until) {
        jdbc.update("""
                UPDATE ingestion_source_state SET utc_date = ?, attempt_count = ?, lease_until = ?
                WHERE source_id = ? AND lease_token = ?
                """, date, attempts, timestamp(until), lease.sourceId(), lease.runId());
    }

    void release(UUID sourceId, Instant nextRunAt, Instant blockedUntil, boolean accessDenied) {
        jdbc.update("""
                UPDATE ingestion_source_state
                SET lease_token = NULL, lease_until = NULL, next_run_at = ?,
                    blocked_until = GREATEST(blocked_until, ?), access_denied = access_denied OR ?
                WHERE source_id = ?
                """, timestamp(nextRunAt), timestamp(blockedUntil), accessDenied, sourceId);
    }

    private IngestionLeaseState map(ResultSet row, int index) throws SQLException {
        return new IngestionLeaseState(row.getObject("source_id", UUID.class),
                row.getObject("lease_token", UUID.class), instant(row, "lease_until"),
                instant(row, "next_run_at"), instant(row, "blocked_until"),
                row.getBoolean("access_denied"), row.getObject("utc_date", LocalDate.class),
                row.getInt("attempt_count"), instant(row, "db_now"));
    }

    private Instant instant(ResultSet row, String column) throws SQLException {
        OffsetDateTime value = row.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    private OffsetDateTime timestamp(Instant value) {
        return value == null ? null : value.atOffset(ZoneOffset.UTC);
    }
}
