package com.careerradar.ingestion;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;

import com.careerradar.catalog.CatalogService;
import com.careerradar.catalog.SourceRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

@SpringBootTest(properties = {
        "spring.flyway.default-schema=scheduling_integration",
        "spring.flyway.schemas=scheduling_integration",
        "spring.datasource.hikari.connection-init-sql=SET search_path TO scheduling_integration",
        "careerradar.ingestion.scheduler.enabled=false",
        "careerradar.ingestion.lease-duration=PT5S",
        "careerradar.ingestion.base-backoff=PT0.001S",
        "careerradar.ingestion.max-backoff=PT0.5S",
        "careerradar.ingestion.daily-attempt-budget=5"
})
class IngestionSchedulingIntegrationTest {
    private static final String JSON = "DEMO_JSON";
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-20T10:00:00Z"), ZoneOffset.UTC);

    @Autowired private SourceRegistry sources;
    @Autowired private CatalogService catalog;
    @Autowired private IngestionService ingestion;
    @Autowired private IngestionLeaseService leases;
    @Autowired private IngestionRunRepository runs;
    @Autowired private PlatformTransactionManager transactions;
    @Autowired private IngestionSettings settings;
    @Autowired private RetryPolicy policy;
    @Autowired private RetrySleeper sleeper;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ApplicationContext context;

    private UUID sourceId;

    @BeforeEach
    void reset() {
        jdbc.update("DELETE FROM listings WHERE is_demo");
        jdbc.update("DELETE FROM jobs WHERE is_demo");
        jdbc.update("DELETE FROM ingestion_source_state WHERE source_id IN (SELECT id FROM sources WHERE is_demo)");
        jdbc.update("DELETE FROM ingestion_runs WHERE source_id IN (SELECT id FROM sources WHERE is_demo)");
        jdbc.update("UPDATE sources SET last_success_at = NULL, enabled = TRUE, scheduled_enabled = TRUE WHERE is_demo");
        sourceId = sources.findByCode(JSON).orElseThrow().id();
    }

    @Test
    void schedulerDisabledByDefaultAndTickOnlyRunsDuePermittedSources() {
        assertThat(context.getBeansOfType(IngestionScheduler.class)).isEmpty();
        var scheduler = new IngestionScheduler(sources, ingestion, leases);
        scheduler.tick();
        assertThat(catalog.countJobs(true)).isEqualTo(17);
        var first = ingestion.history(JSON).get(0);
        assertThat(first.durationMs()).isNotNegative();
        assertThat(first.processed()).isEqualTo(10);
        scheduler.tick();
        assertThat(ingestion.history(JSON)).hasSize(1);
        assertThat(ingestion.history("DEMO_FEED")).hasSize(1);
        assertThat(ingestion.history("JOOBLE_TR")).isEmpty();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM sources WHERE NOT is_demo AND scheduled_enabled",
                Integer.class)).isZero();
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void logsStructuredOperationalSummary(CapturedOutput output) {
        var result = ingestion.ingest(JSON);
        assertThat(output.getAll()).contains("\"message\":\"Ingestion completed\"",
                "\"runId\":\"" + result.id() + "\"", "\"sourceCode\":\"DEMO_JSON\"",
                "\"durationMs\":", "\"attempts\":1", "\"processed\":10");
    }

    @Test
    void unsupportedOrDisabledSourceCannotBeScheduled() {
        var calls = new AtomicInteger();
        var unsupported = service(adapter(JSON, false, (cursor, limit) -> {
            calls.incrementAndGet();
            return page();
        }));
        assertThat(unsupported.ingestScheduled(JSON)).isEmpty();
        assertThat(calls.get()).isZero();
        jdbc.update("UPDATE sources SET scheduled_enabled = FALSE WHERE id = ?", sourceId);
        assertThat(ingestion.ingestScheduled(JSON)).isEmpty();
        jdbc.update("UPDATE sources SET scheduled_enabled = TRUE, enabled = FALSE WHERE id = ?", sourceId);
        assertThat(ingestion.ingestScheduled(JSON)).isEmpty();
        assertThat(ingestion.history(JSON)).isEmpty();
        assertThatThrownBy(() -> jdbc.update("UPDATE sources SET scheduled_enabled = TRUE WHERE code = 'JOOBLE_TR'"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void leasePreventsTwoConcurrentScheduledExecutions() throws Exception {
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var blocking = service(adapter(JSON, true, (cursor, limit) -> {
            entered.countDown();
            await(release);
            return page();
        }));
        var executor = Executors.newSingleThreadExecutor();
        try {
            var pending = executor.submit(() -> blocking.ingestScheduled(JSON));
            assertThat(entered.await(5, TimeUnit.SECONDS)).isTrue();
            assertThat(ingestion.ingestScheduled(JSON)).isEmpty();
            release.countDown();
            assertThat(pending.get(5, TimeUnit.SECONDS).orElseThrow().status()).isEqualTo(IngestionStatus.SUCCESS);
            assertThat(ingestion.history(JSON)).hasSize(1);
        } finally {
            release.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void expiredWorkerCannotWriteAfterReplacementAcquiresLease() throws Exception {
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var stale = service(adapter(JSON, true, (cursor, limit) -> {
            entered.countDown();
            await(release);
            return new JobPage(SyntheticFixtures.board("stale", 20), null, true);
        }));
        var executor = Executors.newSingleThreadExecutor();
        try {
            var pending = executor.submit(() -> stale.ingestScheduled(JSON));
            assertThat(entered.await(5, TimeUnit.SECONDS)).isTrue();
            expireLease();
            assertThat(leases.recoverExpired()).isEqualTo(1);
            var recovered = ingestion.history(JSON).get(0);
            assertThat(recovered.status()).isEqualTo(IngestionStatus.FAILED);
            assertThat(recovered.error()).isEqualTo(IngestionError.LEASE_EXPIRED);
            assertThat(recovered.attempts()).isEqualTo(1);
            assertThat(recovered.durationMs()).isNotNegative();
            assertThat(ingestion.ingestScheduled(JSON)).isPresent();
            release.countDown();
            var staleFailure = catchThrowableOfType(() -> pending.get(5, TimeUnit.SECONDS), ExecutionException.class);
            assertThat(staleFailure.getCause()).isInstanceOf(IngestionException.class)
                    .extracting("code").isEqualTo(IngestionError.LEASE_LOST);
            assertThat(catalog.countJobs(true)).isEqualTo(10);
            assertThat(catalog.findListing(sourceId, "stale-20")).isEmpty();
            assertThat(ingestion.history(JSON)).hasSize(2);
            assertThat(leases.recoverExpired()).isZero();
        } finally {
            release.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void claimRecoversInterruptedRunAndRetainsProgress() {
        var source = sources.findByCode(JSON).orElseThrow();
        var abandoned = leases.claim(source, false).lease();
        leases.reserveAttempt(abandoned, JSON, false, false);
        leases.recordFetched(abandoned, 7);
        expireLease();

        assertThat(ingestion.ingest(JSON).status()).isEqualTo(IngestionStatus.SUCCESS);
        var previous = ingestion.history(JSON).stream()
                .filter(run -> run.id().equals(abandoned.runId())).findFirst().orElseThrow();
        assertThat(previous.error()).isEqualTo(IngestionError.LEASE_EXPIRED);
        assertThat(previous.fetched()).isEqualTo(7);
        assertThat(previous.processed()).isZero();
        assertThat(previous.attempts()).isEqualTo(1);
        assertThat(previous.durationMs()).isNotNegative();
        assertThat(catalog.countJobs(true)).isEqualTo(10);
    }

    @Test
    void heartbeatRenewsAnUnexpiredLease() {
        var lease = leases.claim(sources.findByCode(JSON).orElseThrow(), false).lease();
        jdbc.update("UPDATE ingestion_source_state SET lease_until = clock_timestamp() + interval '2 seconds' WHERE source_id = ?",
                sourceId);
        var before = jdbc.queryForObject("SELECT lease_until FROM ingestion_source_state WHERE source_id = ?",
                OffsetDateTime.class, sourceId);
        leases.renew(lease);
        var after = jdbc.queryForObject("SELECT lease_until FROM ingestion_source_state WHERE source_id = ?",
                OffsetDateTime.class, sourceId);
        assertThat(after).isAfter(before);
    }

    @Test
    void transientFailuresRetryWithEveryAttemptCounted() {
        var calls = new AtomicInteger();
        var retrying = service(adapter(JSON, true, (cursor, limit) -> {
            if (calls.incrementAndGet() < 3) throw new IngestionException(IngestionError.NETWORK_FAILURE);
            return page();
        }));
        var result = retrying.ingest(JSON);
        assertThat(result.status()).isEqualTo(IngestionStatus.SUCCESS);
        assertThat(calls.get()).isEqualTo(3);
        assertThat(result.attempts()).isEqualTo(3);
        assertThat(result.retries()).isEqualTo(2);
        assertThat(result.processed()).isEqualTo(10);
        assertThat(budgetUsed()).isEqualTo(3);
    }

    @Test
    void retriesAreBoundedAndQuotaIncludesRetriesAcrossRuns() {
        var calls = new AtomicInteger();
        var failing = service(adapter(JSON, true, (cursor, limit) -> {
            calls.incrementAndGet();
            throw new IngestionException(IngestionError.TIMEOUT);
        }));
        var first = failing.ingest(JSON);
        assertThat(first.status()).isEqualTo(IngestionStatus.FAILED);
        assertThat(first.error()).isEqualTo(IngestionError.TIMEOUT);
        assertThat(first.attempts()).isEqualTo(3);
        assertThat(first.retries()).isEqualTo(2);
        var second = failing.ingest(JSON);
        assertThat(second.error()).isEqualTo(IngestionError.QUOTA_EXHAUSTED);
        assertThat(second.attempts()).isEqualTo(2);
        assertThat(second.retries()).isEqualTo(1);
        assertThat(calls.get()).isEqualTo(5);
        assertThat(budgetUsed()).isEqualTo(5);
        assertThatThrownBy(() -> failing.ingest(JSON)).isInstanceOf(IngestionException.class);
        assertThat(failing.ingestScheduled(JSON)).isEmpty();
        assertThat(calls.get()).isEqualTo(5);
    }

    @Test
    void budgetResetsOnlyWhenUtcDateAdvances() {
        assertThat(ingestion.ingest(JSON).attempts()).isEqualTo(1);
        jdbc.update("""
                UPDATE ingestion_source_state SET utc_date = (clock_timestamp() AT TIME ZONE 'UTC')::date - 1,
                    attempt_count = 5 WHERE source_id = ?
                """, sourceId);
        assertThat(ingestion.ingest(JSON).status()).isEqualTo(IngestionStatus.SUCCESS);
        assertThat(budgetUsed()).isEqualTo(1);
    }

    @Test
    void respectsRateLimitRetryAfterWithoutBlockingThread() {
        Instant retryAt = Instant.now().plusSeconds(7200).truncatedTo(java.time.temporal.ChronoUnit.MICROS);
        var calls = new AtomicInteger();
        var limited = service(adapter(JSON, true, (cursor, limit) -> {
            calls.incrementAndGet();
            throw new IngestionException(IngestionError.RATE_LIMITED, retryAt);
        }));
        var result = limited.ingest(JSON);
        assertThat(result.error()).isEqualTo(IngestionError.RATE_LIMITED);
        assertThat(result.attempts()).isEqualTo(1);
        assertThat(result.retries()).isZero();
        assertThat(blockedUntil()).isEqualTo(retryAt);
        assertThatThrownBy(() -> limited.ingest(JSON)).isInstanceOf(IngestionException.class)
                .extracting("retryAt").isEqualTo(retryAt);
        assertThat(limited.ingestScheduled(JSON)).isEmpty();
        assertThat(calls.get()).isEqualTo(1);
    }

    @Test
    void longRetryAfterOnTransientFailureIsDeferredInsteadOfShortened() {
        Instant retryAt = Instant.now().plusSeconds(3600).truncatedTo(java.time.temporal.ChronoUnit.MICROS);
        var delayed = service(adapter(JSON, true, (cursor, limit) -> {
            throw new IngestionException(IngestionError.UPSTREAM_UNAVAILABLE, retryAt);
        }));
        var result = delayed.ingest(JSON);
        assertThat(result.error()).isEqualTo(IngestionError.UPSTREAM_UNAVAILABLE);
        assertThat(result.attempts()).isEqualTo(1);
        assertThat(result.retries()).isZero();
        assertThat(blockedUntil()).isEqualTo(retryAt);
        assertThat(delayed.ingestScheduled(JSON)).isEmpty();
    }

    @Test
    void shortRetryAfterOnTransientFailureIsRespectedBeforeNextAttempt() {
        var retryAt = new AtomicReference<Instant>();
        var calls = new AtomicInteger();
        var retrying = service(adapter(JSON, true, (cursor, limit) -> {
            Instant dbNow = jdbc.queryForObject("SELECT clock_timestamp()", OffsetDateTime.class).toInstant();
            if (calls.incrementAndGet() == 1) {
                retryAt.set(dbNow.plusMillis(150));
                throw new IngestionException(IngestionError.UPSTREAM_UNAVAILABLE, retryAt.get());
            }
            assertThat(dbNow).isAfterOrEqualTo(retryAt.get());
            return page();
        }));
        var result = retrying.ingest(JSON);
        assertThat(result.status()).isEqualTo(IngestionStatus.SUCCESS);
        assertThat(result.attempts()).isEqualTo(2);
        assertThat(result.retries()).isEqualTo(1);
    }

    @Test
    void rateLimitWithoutRetryAfterDefersUntilNextUtcDay() {
        var service = service(adapter(JSON, true, (cursor, limit) -> {
            throw new IngestionException(IngestionError.RATE_LIMITED);
        }));
        var result = service.ingest(JSON);
        assertThat(result.error()).isEqualTo(IngestionError.RATE_LIMITED);
        var expected = result.finishedAt().atOffset(ZoneOffset.UTC).toLocalDate()
                .plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
        assertThat(blockedUntil()).isEqualTo(expected);
        assertThat(service.ingestScheduled(JSON)).isEmpty();
    }

    @Test
    void revokedSchedulingPermissionDiscardsInFlightResults() {
        var service = service(adapter(JSON, true, (cursor, limit) -> {
            jdbc.update("UPDATE sources SET scheduled_enabled = FALSE WHERE id = ?", sourceId);
            return page();
        }));
        var result = service.ingestScheduled(JSON).orElseThrow();
        assertThat(result.status()).isEqualTo(IngestionStatus.FAILED);
        assertThat(result.error()).isEqualTo(IngestionError.SOURCE_NOT_ALLOWED);
        assertThat(result.fetched()).isEqualTo(10);
        assertThat(result.processed()).isZero();
        assertThat(catalog.countJobs(true)).isZero();
    }

    @Test
    void accessDeniedStopsManualAndScheduledAttemptsUntilOperatorReview() {
        var calls = new AtomicInteger();
        var denied = service(adapter(JSON, true, (cursor, limit) -> {
            calls.incrementAndGet();
            throw new IngestionException(IngestionError.ACCESS_DENIED);
        }));
        var result = denied.ingest(JSON);
        assertThat(result.error()).isEqualTo(IngestionError.ACCESS_DENIED);
        assertThat(result.attempts()).isEqualTo(1);
        assertThat(result.retries()).isZero();
        assertThatThrowsAccessDenied(denied);
        assertThat(denied.ingestScheduled(JSON)).isEmpty();
        assertThat(calls.get()).isEqualTo(1);
    }

    @Test
    void interruptedRetryFinishesRunAndPreservesInterruptFlag() throws Exception {
        var failing = adapter(JSON, true, (cursor, limit) -> {
            throw new IngestionException(IngestionError.TIMEOUT);
        });
        var service = new IngestionService(sources, catalog, runs, leases, List.of(failing),
                transactions, CLOCK, settings, policy, delay -> { throw new InterruptedException(); });
        var executor = Executors.newSingleThreadExecutor();
        try {
            var result = executor.submit(() -> {
                var run = service.ingest(JSON);
                assertThat(Thread.currentThread().isInterrupted()).isTrue();
                return run;
            }).get(5, TimeUnit.SECONDS);
            assertThat(result.status()).isEqualTo(IngestionStatus.FAILED);
            assertThat(result.error()).isEqualTo(IngestionError.INTERRUPTED);
            assertThat(result.attempts()).isEqualTo(1);
            assertThat(result.retries()).isZero();
            assertThat(catalog.countJobs(true)).isZero();
        } finally {
            executor.shutdownNow();
        }
    }

    private void assertThatThrowsAccessDenied(IngestionService denied) {
        assertThatThrownBy(() -> denied.ingest(JSON)).isInstanceOf(IngestionException.class)
                .extracting("code").isEqualTo(IngestionError.ACCESS_DENIED);
    }

    private void expireLease() {
        jdbc.update("UPDATE ingestion_source_state SET lease_until = clock_timestamp() - interval '1 second' WHERE source_id = ?",
                sourceId);
    }

    private int budgetUsed() {
        return jdbc.queryForObject("SELECT attempt_count FROM ingestion_source_state WHERE source_id = ?",
                Integer.class, sourceId);
    }

    private Instant blockedUntil() {
        return jdbc.queryForObject("SELECT blocked_until FROM ingestion_source_state WHERE source_id = ?",
                OffsetDateTime.class, sourceId).toInstant();
    }

    private IngestionService service(JobSourceAdapter adapter) {
        return new IngestionService(sources, catalog, runs, leases, List.of(adapter), transactions,
                CLOCK, settings, policy, sleeper);
    }

    private JobSourceAdapter adapter(String code, boolean scheduled, BiFunction<String, Integer, JobPage> fetch) {
        return new JobSourceAdapter() {
            public String sourceCode() { return code; }
            public boolean supportsScheduledIngestion() { return scheduled; }
            public JobPage fetch(String cursor, int limit) { return fetch.apply(cursor, limit); }
        };
    }

    private JobPage page() {
        return new JobPage(SyntheticFixtures.board("json", 0), null, true);
    }

    private void await(CountDownLatch latch) {
        try {
            if (!latch.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("test timeout");
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IngestionException(IngestionError.INTERRUPTED);
        }
    }
}
