package com.careerradar.ingestion;

import com.careerradar.catalog.JobicyCatalog;
import com.careerradar.catalog.SourceRegistry;
import com.careerradar.ingestion.jobicy.JobicyFeed;
import java.time.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.ResourceAccessException;

@Service
class JobicyMonitor {
    private final SourceRegistry sources;
    private final IngestionLeaseService leases;
    private final JobicyCatalog catalog;
    private final JobicyFeed feed;
    private final RetrySleeper sleeper;
    private final RetryPolicy retries;
    private final TransactionTemplate tx;
    private final JdbcTemplate jdbc;
    private final boolean enabled;
    private final int minutes;
    private final int budget;

    JobicyMonitor(SourceRegistry sources, IngestionLeaseService leases, JobicyCatalog catalog,
                  JobicyFeed feed, RetrySleeper sleeper, RetryPolicy retries, TransactionTemplate tx, JdbcTemplate jdbc,
                  @Value("${careerradar.jobicy.enabled:false}") boolean enabled,
                  @Value("${careerradar.jobicy.interval-minutes:360}") int minutes,
                  @Value("${careerradar.jobicy.daily-budget:12}") int budget) {
        this.sources = sources;
        this.leases = leases;
        this.catalog = catalog;
        this.feed = feed;
        this.sleeper = sleeper;
        this.retries = retries;
        this.tx = tx;
        this.jdbc = jdbc;
        this.enabled = enabled && catalog.localEnabled();
        if (minutes < 60 || minutes > 10080 || budget < 3 || budget > 72)
            throw new IllegalArgumentException("INVALID_JOBICY_SETTINGS");
        this.minutes = minutes;
        this.budget = budget;
    }

    boolean enabled() { return enabled; }
    int minutes() { return minutes; }

    void tick() {
        if (Instant.now().atZone(ZoneOffset.UTC).getMinute() != 0) runDue();
    }

    void runDue() {
        if (!enabled) return;
        var source = sources.findByCode("JOBICY").orElseThrow();
        var lease = leases.claimJobicy(source, minutes).lease();
        if (lease == null) return;
        var attempts = new AtomicInteger();
        try {
            int previousFailures = failuresSinceSuccess(source.id());
            String cursor = jdbc.query("""
                    SELECT jobicy_cursor FROM ingestion_source_state
                    WHERE source_id=? AND jobicy_cursor_until > clock_timestamp()
                    AND jobicy_head_at > clock_timestamp() + interval '5 minutes'
                    AND utc_date = (now() AT TIME ZONE 'UTC')::date
                    """, (row, index) -> row.getString(1), source.id()).stream().findFirst().orElse(null);
            var result = feed.load(catalog.verificationQueue(), () -> {
                if (attempts.getAndIncrement() > 0) {
                    try { sleeper.sleep(Duration.ofSeconds(61)); }
                    catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        throw new IngestionException(IngestionError.INTERRUPTED);
                    }
                }
                leases.reserveJobicy(lease, budget, previousFailures > 0 && attempts.get() == 1, attempts.get() == 1);
            }, cursor);
            Instant checked = Instant.now();
            tx.executeWithoutResult(status -> {
                leases.fenceJobicy(lease);
                var counts = catalog.synchronize(result.rows(), result.states(), checked);
                jdbc.update("""
                    UPDATE ingestion_runs SET discovered_count=?,updated_count=?,active_count=?,closed_count=?,unknown_count=?
                    WHERE id=?
                    """, counts.discovered(), counts.updated(), counts.active(), counts.closed(), counts.unknown(), lease.runId());
                leases.finish(lease, IngestionStatus.SUCCESS, result.fetched(), result.rows().size(), 0, null, null);
                if (cursor != null) restoreHead(lease);
                else scheduleExtraPage(lease, result.nextCursor());
            });
        } catch (RuntimeException failure) {
            var code = failure instanceof IngestionException e ? e.code()
                    : failure instanceof ResourceAccessException ? IngestionError.NETWORK_FAILURE : IngestionError.FETCH_FAILED;
            Instant hint = failure instanceof IngestionException e ? e.retryAt() : null;
            // Defer transient retries to a later tick. Never repeat an HTTP operation in this run.
            int failures = failuresSinceSuccess(source.id());
            var retry = retries.canRetry(code, failures)
                    ? Instant.now().plusSeconds(3600L << failures).plus(retries.delay(failures)) : hint;
            tx.executeWithoutResult(status -> {
                leases.finish(lease, IngestionStatus.FAILED, 0, 0, 0, code, retry);
                restoreHead(lease);
            });
        }
    }

    // An optional page must never consume a slot reserved for a fresh search.
    static boolean hasRoom(Instant now, int minutes, int remaining) {
        var utc = now.atOffset(ZoneOffset.UTC);
        long secondsLeft = 86400 - utc.toLocalTime().toSecondOfDay();
        return secondsLeft > 600 && remaining >= 3 * (1 + (secondsLeft - 1) / (minutes * 60L));
    }

    private void scheduleExtraPage(IngestionLease lease, String next) {
        int used = jdbc.queryForObject("SELECT attempt_count FROM ingestion_source_state WHERE source_id=?",
                Integer.class, lease.sourceId());
        boolean extra = next != null && hasRoom(Instant.now(), minutes, budget - used);
        jdbc.update("""
            UPDATE ingestion_source_state SET jobicy_cursor=?, jobicy_cursor_until=CASE WHEN ?
                THEN least(clock_timestamp()+interval '30 minutes', date_trunc('day',now(),'UTC')+interval '23 hours 55 minutes') END,
                jobicy_head_at=CASE WHEN ? THEN next_run_at END,
                next_run_at=CASE WHEN ? THEN clock_timestamp()+interval '5 minutes' ELSE next_run_at END
            WHERE source_id=?
            """, extra ? next : null, extra, extra, extra, lease.sourceId());
    }

    private void restoreHead(IngestionLease lease) {
        jdbc.update("""
            UPDATE ingestion_source_state SET next_run_at=greatest(jobicy_head_at,blocked_until),
                jobicy_head_at=NULL,jobicy_cursor=NULL,jobicy_cursor_until=NULL
            WHERE source_id=? AND jobicy_head_at IS NOT NULL
            """, lease.sourceId());
    }

    private int failuresSinceSuccess(java.util.UUID id) {
        return jdbc.queryForObject("""
            SELECT count(*) FROM ingestion_runs WHERE source_id=? AND status='FAILED'
            AND error_code IN ('NETWORK_FAILURE','UPSTREAM_UNAVAILABLE','TIMEOUT')
            AND started_at > coalesce((SELECT max(started_at) FROM ingestion_runs
                WHERE source_id=? AND status='SUCCESS'),'-infinity'::timestamptz)
            """, Integer.class, id, id);
    }
}
