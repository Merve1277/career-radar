package com.careerradar.ingestion;

import com.careerradar.catalog.JobicyCatalog;
import java.time.Instant;
import java.time.Duration;
import java.sql.ResultSet;
import java.sql.SQLException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
class MonitoringController {
    private final JobicyMonitor monitor;
    private final JobicyCatalog catalog;
    private final JdbcTemplate jdbc;

    MonitoringController(JobicyMonitor monitor, JobicyCatalog catalog, JdbcTemplate jdbc) {
        this.monitor = monitor;
        this.catalog = catalog;
        this.jdbc = jdbc;
    }

    record Summary(boolean enabled, Instant lastSuccess, Instant nextRun, String freshness, String lastStatus,
                   int discovered, int updated, int active, int closed, int unknown) {}

    private Instant instant(ResultSet row, String column) throws SQLException {
        var time = row.getTimestamp(column);
        return time == null ? null : time.toInstant();
    }

    @GetMapping("/api/v1/monitoring")
    Summary read() {
        if (!catalog.localEnabled()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        boolean automation = monitor.enabled() && catalog.authorized();
        return jdbc.queryForObject("""
            SELECT s.last_success_at, t.next_run_at, t.access_denied, r.*
            FROM sources s LEFT JOIN ingestion_source_state t ON t.source_id=s.id
            LEFT JOIN LATERAL (SELECT * FROM ingestion_runs WHERE source_id=s.id ORDER BY started_at DESC LIMIT 1) r ON true
            WHERE s.code='JOBICY'
            """, (row,i) -> {
                var success = instant(row,"last_success_at");
                var enabled = automation && !row.getBoolean("access_denied");
                var status = row.getString("status");
                var freshness = success == null ? "EMPTY" :
                        success.plus(Duration.ofMinutes(monitor.minutes())).isBefore(Instant.now()) ? "STALE" : "RECENT";
                return new Summary(enabled, success, enabled && !"RUNNING".equals(status) ? instant(row,"next_run_at") : null,
                        freshness,status,row.getInt("discovered_count"),row.getInt("updated_count"),
                        row.getInt("active_count"),row.getInt("closed_count"),row.getInt("unknown_count"));
            });
    }
}
