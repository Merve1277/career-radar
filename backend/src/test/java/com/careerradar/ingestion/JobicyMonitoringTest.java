package com.careerradar.ingestion;

import com.careerradar.catalog.JobicyCatalog;
import com.careerradar.catalog.SourceRegistry;
import com.careerradar.ingestion.jobicy.JobicyFeed;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.ResourceAccessException;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(properties={
    "spring.profiles.active=local-live",
    "spring.flyway.default-schema=jobicy_monitor_test",
    "spring.flyway.schemas=jobicy_monitor_test",
    "spring.datasource.hikari.connection-init-sql=SET search_path TO jobicy_monitor_test",
    "careerradar.jobicy.enabled=false"
})
class JobicyMonitoringTest {
    @Autowired IngestionLeaseService leases;
    @Autowired SourceRegistry sources;
    @Autowired JobicyCatalog catalog;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate tx;
    @Autowired RetryPolicy retry;
    @Autowired JobicyMonitor disabled;

    @BeforeEach void reset() {
        jdbc.update("DELETE FROM ingestion_source_state");
        jdbc.update("DELETE FROM ingestion_runs");
    }

    JobicyMonitor monitor(JobicyFeed feed) {
        return new JobicyMonitor(sources, leases,catalog,feed,delay->{},retry,tx,jdbc,true,360,3);
    }

    @Test void disabledAndConcurrentTriggersDoNotIssueExtraRequests() throws Exception {
        disabled.runDue();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM ingestion_runs",Integer.class)).isZero();
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var worker = monitor(new JobicyFeed(null) {
            public Result load(List<Long> queue,Runnable reserve, String cursor) {
                reserve.run();
                entered.countDown();
                try { assertThat(release.await(5,TimeUnit.SECONDS)).isTrue(); }
                catch (InterruptedException e) { throw new AssertionError(e); }
                return new Result(List.of(),Map.of(),0);
            }
        });
        var pool = Executors.newSingleThreadExecutor();
        try {
            var run = pool.submit(worker::runDue);
            assertThat(entered.await(5,TimeUnit.SECONDS)).isTrue();
            worker.runDue();
            release.countDown();
            run.get(5,TimeUnit.SECONDS);
            worker.runDue();
            assertThat(jdbc.queryForObject("SELECT status FROM ingestion_runs",String.class)).isEqualTo("SUCCESS");
        } finally { release.countDown(); pool.shutdownNow(); }
    }

    @Test void expiredOwnerIsFencedAndBudgetSurvivesRecovery() {
        var source = sources.findByCode("JOBICY").orElseThrow();
        var old = leases.claimJobicy(source,360).lease();
        leases.reserveJobicy(old,3,false,true);
        jdbc.update("UPDATE ingestion_source_state SET lease_until=now()-interval '1 minute'");
        assertThat(leases.recoverExpired()).isOne();
        var current = leases.claimJobicy(source,360).lease();
        assertThatThrownBy(()->tx.executeWithoutResult(s->leases.fenceJobicy(old))).hasMessage("LEASE_LOST");
        assertThatThrownBy(()->leases.reserveJobicy(current,3,false,true)).hasMessage("QUOTA_EXHAUSTED");
        assertThatThrownBy(()->leases.reserveJobicy(current,12,false,true)).hasMessage("NOT_DUE");
        assertThat(jdbc.queryForObject("SELECT attempt_count FROM ingestion_source_state",Integer.class)).isOne();
    }

    @Test void failureAndRetryAfterPersistWithoutClosingJobs() {
        for (boolean rate : List.of(false,true)) {
            reset();
            var worker = monitor(new JobicyFeed(null) {
                public Result load(List<Long> queue,Runnable reserve, String cursor) {
                    reserve.run();
                    if (rate) throw new IngestionException(IngestionError.RATE_LIMITED,Instant.now().plusSeconds(43200));
                    throw new ResourceAccessException("offline");
                }
            });
            worker.runDue();
            worker.runDue();
            assertThat(jdbc.queryForObject("SELECT error_code FROM ingestion_runs",String.class))
                    .isEqualTo(rate ? "RATE_LIMITED" : "NETWORK_FAILURE");
            assertThat(jdbc.queryForObject("SELECT next_run_at>now()+? * interval '1 minute' FROM ingestion_source_state",
                    Boolean.class, rate ? 719 : 59)).isTrue();
        }
    }
    @Test void continuationSurvivesRestartAndExpiresWithoutExtraRequests() {
        var seen = new java.util.ArrayList<String>();
        var stub = new JobicyFeed(null) {
            @Override public Result load(List<Long> queue, Runnable reserve, String cursor) {
                seen.add(cursor);
                return new Result(List.of(), Map.of(), 0, cursor == null ? "second" : "third");
            }
        };
        assertThat(JobicyMonitor.hasRoom(Instant.parse("2026-01-01T01:00:00Z"),360,9)).isFalse();
        assertThat(JobicyMonitor.hasRoom(Instant.parse("2026-01-01T20:00:00Z"),360,3)).isTrue();
        for (int i = 0; i < 4; i++) {
            if (i == 1 || i == 3) jdbc.update("""
                UPDATE ingestion_source_state SET jobicy_cursor='second',utc_date=(now() AT TIME ZONE 'UTC')::date,
                    jobicy_head_at=now()+interval '5 hours', jobicy_cursor_until=now()+interval '30 minutes'
                """);
            jdbc.update("UPDATE ingestion_source_state SET next_run_at=now()-interval '1 minute'");
            if (i == 3) jdbc.update("UPDATE ingestion_source_state SET jobicy_cursor_until=now()");
            monitor(stub).runDue();
        }
        assertThat(seen).containsExactly(null, "second", null, null);
    }
}
