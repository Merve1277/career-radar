package com.careerradar.ingestion.jooble;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class JoobleQuotaRepository implements JoobleQuota {
    private final JdbcTemplate jdbc;

    JoobleQuotaRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void reserve(UUID sourceId, Instant now) {
        var utc = now.atOffset(ZoneOffset.UTC);
        try {
            int changed = jdbc.update("""
                    INSERT INTO jooble_request_state (source_id, utc_date, request_count)
                    VALUES (?, ?, 1)
                    ON CONFLICT (source_id) DO UPDATE SET
                        utc_date = EXCLUDED.utc_date,
                        request_count = CASE WHEN jooble_request_state.utc_date < EXCLUDED.utc_date
                            THEN 1 ELSE jooble_request_state.request_count + 1 END
                    WHERE NOT jooble_request_state.access_denied
                      AND (jooble_request_state.blocked_until IS NULL OR jooble_request_state.blocked_until <= ?)
                      AND (jooble_request_state.utc_date < EXCLUDED.utc_date OR
                           (jooble_request_state.utc_date = EXCLUDED.utc_date AND jooble_request_state.request_count < 80))
                    """, sourceId, utc.toLocalDate(), utc);
            if (changed == 0) {
                throw jdbc.queryForObject("""
                        SELECT access_denied, blocked_until, utc_date, request_count FROM jooble_request_state WHERE source_id = ?
                        """, (row, index) -> {
                    if (row.getBoolean("access_denied")) {
                        return new JoobleException(JoobleError.ACCESS_DENIED);
                    }
                    OffsetDateTime blocked = row.getObject("blocked_until", OffsetDateTime.class);
                    var date = row.getObject("utc_date", java.time.LocalDate.class);
                    Instant retryAt = now;
                    if (date.isAfter(utc.toLocalDate())
                            || (date.equals(utc.toLocalDate()) && row.getInt("request_count") >= 80)) {
                        retryAt = date.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
                    }
                    if (blocked != null && blocked.toInstant().isAfter(retryAt)) {
                        retryAt = blocked.toInstant();
                    }
                    return new JoobleException(JoobleError.RATE_LIMITED, retryAt);
                }, sourceId);
            }
        } catch (DataAccessException unavailable) {
            throw new JoobleException(JoobleError.STORAGE_UNAVAILABLE);
        }
    }

    @Override
    public void rateLimited(UUID sourceId, Instant retryAt) {
        try {
            int changed = jdbc.update("""
                    UPDATE jooble_request_state
                    SET blocked_until = GREATEST(blocked_until, ?)
                    WHERE source_id = ?
                    """, retryAt.atOffset(ZoneOffset.UTC), sourceId);
            if (changed != 1) {
                throw new JoobleException(JoobleError.STORAGE_UNAVAILABLE);
            }
        } catch (DataAccessException unavailable) {
            throw new JoobleException(JoobleError.STORAGE_UNAVAILABLE);
        }
    }

    @Override
    public void accessDenied(UUID sourceId) {
        try {
            int changed = jdbc.update("UPDATE jooble_request_state SET access_denied = TRUE WHERE source_id = ?",
                    sourceId);
            if (changed != 1) {
                throw new JoobleException(JoobleError.STORAGE_UNAVAILABLE);
            }
        } catch (DataAccessException unavailable) {
            throw new JoobleException(JoobleError.STORAGE_UNAVAILABLE);
        }
    }
}
