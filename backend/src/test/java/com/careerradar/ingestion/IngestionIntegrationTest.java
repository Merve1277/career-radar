package com.careerradar.ingestion;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.BiFunction;

import com.careerradar.catalog.CatalogService;
import com.careerradar.catalog.IncomingJob;
import com.careerradar.catalog.JobLevel;
import com.careerradar.catalog.SourceRegistry;
import com.careerradar.catalog.SourceStatus;
import com.careerradar.catalog.WorkMode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "spring.flyway.default-schema=m2_integration",
        "spring.flyway.schemas=m2_integration",
        "spring.datasource.hikari.connection-init-sql=SET search_path TO m2_integration",
        "careerradar.ingestion.base-backoff=PT0.001S",
        "careerradar.ingestion.max-backoff=PT0.002S"
})
class IngestionIntegrationTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-20T10:00:00Z"), ZoneOffset.UTC);
    @Autowired private SourceRegistry sources;
    @Autowired private CatalogService catalog;
    @Autowired private IngestionService ingestion;
    @Autowired private IngestionRunRepository runs;
    @Autowired private PlatformTransactionManager transactions;
    @Autowired private IngestionLeaseService leases;
    @Autowired private IngestionSettings settings;
    @Autowired private RetryPolicy retryPolicy;
    @Autowired private RetrySleeper sleeper;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void clearSyntheticRows() {
        jdbc.update("DELETE FROM listings WHERE is_demo");
        jdbc.update("DELETE FROM jobs WHERE is_demo");
        jdbc.update("DELETE FROM ingestion_source_state WHERE source_id IN (SELECT id FROM sources WHERE is_demo)");
        jdbc.update("DELETE FROM ingestion_runs WHERE source_id IN (SELECT id FROM sources WHERE is_demo)");
        jdbc.update("UPDATE sources SET last_success_at = NULL WHERE is_demo");
    }

    @Test
    void registryContains34DisabledResearchSourcesAndTwoVerifiedDemoSources() {
        var all = sources.findAll();
        assertThat(all).hasSize(36);
        assertThat(all.stream().filter(source -> !source.demo()).toList()).hasSize(34)
                .allSatisfy(source -> assertThat(source.enabled()).isFalse());
        assertThat(all.stream().filter(source -> !source.demo() && source.status() == SourceStatus.MANUAL_ONLY)).hasSize(23);
        assertThat(all.stream().filter(source -> !source.demo() && source.status() == SourceStatus.PERMISSION_REQUIRED)).hasSize(8);
        assertThat(all.stream().filter(source -> !source.demo() && source.status() == SourceStatus.UNVERIFIED)).hasSize(2);
        assertThat(all.stream().filter(source -> source.demo())).hasSize(2)
                .allSatisfy(source -> assertThat(source.syntheticIngestionAllowed()).isTrue());
    }

    @Test
    void ingestsTwoBoardsAndDeduplicatesThreeOverlapsIdempotently() {
        assertThat(ingestion.ingest("DEMO_JSON").accepted()).isEqualTo(10);
        assertThat(ingestion.ingest("DEMO_FEED").status()).isEqualTo(IngestionStatus.SUCCESS);
        assertThat(catalog.countJobs(true)).isEqualTo(17);
        var json = sources.findByCode("DEMO_JSON").orElseThrow();
        var feed = sources.findByCode("DEMO_FEED").orElseThrow();
        var first = catalog.findListing(json.id(), "json-7").orElseThrow();
        var second = catalog.findListing(feed.id(), "feed-7").orElseThrow();
        assertThat(first.jobId()).isEqualTo(second.jobId());
        assertThat(first.applyUrl()).isNull();
        assertThat(first.demo()).isTrue();
        ingestion.ingest("DEMO_JSON");
        ingestion.ingest("DEMO_FEED");
        assertThat(catalog.countJobs(true)).isEqualTo(17);
        assertThat(catalog.findListing(json.id(), "json-7").orElseThrow().id()).isEqualTo(first.id());
        assertThat(ingestion.history("DEMO_JSON")).hasSize(2)
                .allSatisfy(run -> assertThat(run.status()).isEqualTo(IngestionStatus.SUCCESS));
        assertThat(sources.findByCode("DEMO_JSON").orElseThrow().lastSuccessAt()).isNotNull();
    }

    @Test
    void blocksRealSourcesEvenWhenAdapterIsPresent() {
        var blocked = service(adapter("JOOBLE_TR", (cursor, limit) -> {
            throw new AssertionError("Adapter must not be called");
        }));
        assertThatThrownBy(() -> blocked.ingest("JOOBLE_TR")).isInstanceOf(IngestionException.class)
                .extracting("code").isEqualTo(IngestionError.SOURCE_NOT_ALLOWED);
        assertThat(blocked.history("JOOBLE_TR")).isEmpty();
        assertThatThrownBy(() -> blocked.ingest("UNKNOWN_SOURCE")).isInstanceOf(IngestionException.class)
                .extracting("code").isEqualTo(IngestionError.SOURCE_NOT_FOUND);
    }

    @Test
    void reportsPartialRunAndPreservesMissingListingsOnInvalidRecords() {
        ingestion.ingest("DEMO_JSON");
        var source = sources.findByCode("DEMO_JSON").orElseThrow();
        var sample = SyntheticFixtures.board("json", 0);
        var invalid = new IncomingJob("invalid", "", "Demo Company", null, null, null, null, null, null, null);
        var result = service(new SyntheticJobSourceAdapter("DEMO_JSON", List.of(sample.get(0), invalid))).ingest("DEMO_JSON");
        assertThat(result.status()).isEqualTo(IngestionStatus.PARTIAL);
        assertThat(result.fetched()).isEqualTo(2);
        assertThat(result.accepted()).isEqualTo(1);
        assertThat(result.rejected()).isEqualTo(1);
        assertThat(result.error()).isEqualTo(IngestionError.INVALID_RECORD);
        assertThat(catalog.findListing(source.id(), "json-1").orElseThrow().missingCount()).isZero();
        assertThat(catalog.countJobs(true)).isEqualTo(10);
    }

    @Test
    void failedEmptyOrTimeoutSnapshotCannotCloseListings() {
        ingestion.ingest("DEMO_JSON");
        var source = sources.findByCode("DEMO_JSON").orElseThrow();
        var empty = service(new SyntheticJobSourceAdapter("DEMO_JSON", List.of())).ingest("DEMO_JSON");
        assertThat(empty.status()).isEqualTo(IngestionStatus.FAILED);
        assertThat(empty.error()).isEqualTo(IngestionError.EMPTY_SNAPSHOT);
        var failed = service(adapter("DEMO_JSON", (cursor, limit) -> {
            throw new IngestionException(IngestionError.TIMEOUT);
        })).ingest("DEMO_JSON");
        assertThat(failed.status()).isEqualTo(IngestionStatus.FAILED);
        assertThat(failed.error()).isEqualTo(IngestionError.TIMEOUT);
        assertThat(catalog.findListing(source.id(), "json-1").orElseThrow().missingCount()).isZero();
    }

    @Test
    void repeatedCursorReportsPartialAndDoesNotCloseMissingListings() {
        ingestion.ingest("DEMO_JSON");
        var sample = SyntheticFixtures.board("json", 0);
        var result = service(adapter("DEMO_JSON", (cursor, limit) ->
                new JobPage(List.of(cursor == null ? sample.get(0) : sample.get(1)), "repeat", false)))
                .ingest("DEMO_JSON");
        assertThat(result.status()).isEqualTo(IngestionStatus.PARTIAL);
        assertThat(result.error()).isEqualTo(IngestionError.INVALID_CURSOR);
        assertThat(result.accepted()).isEqualTo(2);
    }

    @Test
    void closesOnlyAfterTwoSuccessfulMissingSnapshotsAndReopensSameIdentity() {
        ingestion.ingest("DEMO_JSON");
        var source = sources.findByCode("DEMO_JSON").orElseThrow();
        var original = catalog.findListing(source.id(), "json-1").orElseThrow();
        var reduced = service(new SyntheticJobSourceAdapter("DEMO_JSON",
                List.of(SyntheticFixtures.board("json", 0).get(0))));
        reduced.ingest("DEMO_JSON");
        assertThat(catalog.findListing(source.id(), "json-1").orElseThrow().active()).isTrue();
        reduced.ingest("DEMO_JSON");
        assertThat(catalog.findListing(source.id(), "json-1").orElseThrow().active()).isFalse();
        assertThat(catalog.findJob(original.jobId()).orElseThrow().open()).isFalse();
        ingestion.ingest("DEMO_JSON");
        var reopened = catalog.findListing(source.id(), "json-1").orElseThrow();
        assertThat(reopened.jobId()).isEqualTo(original.jobId());
        assertThat(reopened.active()).isTrue();
        assertThat(catalog.findJob(original.jobId()).orElseThrow().open()).isTrue();
    }

    @Test
    void keepsJobOpenWhenAnotherSourceStillListsIt() {
        ingestion.ingest("DEMO_JSON");
        ingestion.ingest("DEMO_FEED");
        var json = sources.findByCode("DEMO_JSON").orElseThrow();
        var shared = catalog.findListing(json.id(), "json-7").orElseThrow();
        var reduced = service(new SyntheticJobSourceAdapter("DEMO_JSON",
                List.of(SyntheticFixtures.board("json", 0).get(0))));
        reduced.ingest("DEMO_JSON");
        reduced.ingest("DEMO_JSON");
        assertThat(catalog.findListing(json.id(), "json-7").orElseThrow().active()).isFalse();
        assertThat(catalog.findJob(shared.jobId()).orElseThrow().open()).isTrue();
    }

    @Test
    void rejectsReusedExternalIdentityWithDifferentPostingUrl() {
        ingestion.ingest("DEMO_JSON");
        var source = sources.findByCode("DEMO_JSON").orElseThrow();
        var original = catalog.findListing(source.id(), "json-0").orElseThrow();
        var conflict = new IncomingJob("json-0", original.title(), original.company(), "06",
                JobLevel.INTERN, WorkMode.HYBRID, List.of(), "https://demo.invalid/jobs/different", null, null);
        var result = service(new SyntheticJobSourceAdapter("DEMO_JSON", List.of(conflict))).ingest("DEMO_JSON");
        assertThat(result.status()).isEqualTo(IngestionStatus.PARTIAL);
        assertThat(result.error()).isEqualTo(IngestionError.IDENTITY_CONFLICT);
        assertThat(catalog.findListing(source.id(), "json-0").orElseThrow().jobId()).isEqualTo(original.jobId());
    }

    @Test
    void doesNotMergeDifferentUrlsOrGenericCareerPages() {
        var records = new ArrayList<IncomingJob>();
        for (int i = 0; i < 4; i++) {
            records.add(new IncomingJob("id-" + i, "Demo — Java", "Demo Studio", "06",
                    JobLevel.INTERN, WorkMode.HYBRID, List.of(),
                    i < 2 ? "https://demo.invalid/jobs/" + i : "https://demo.invalid/careers", null, null));
        }
        assertThat(service(new SyntheticJobSourceAdapter("DEMO_JSON", records)).ingest("DEMO_JSON").accepted()).isEqualTo(4);
        assertThat(catalog.countJobs(true)).isEqualTo(4);
    }

    @Test
    void oneConcurrentRunPerSourceIsEnforced() throws Exception {
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var blocking = service(adapter("DEMO_JSON", (cursor, limit) -> {
            entered.countDown();
            try {
                if (!release.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("test timeout");
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("interrupted");
            }
            return new JobPage(SyntheticFixtures.board("json", 0), null, true);
        }));
        var executor = Executors.newSingleThreadExecutor();
        try {
            var pending = executor.submit(() -> blocking.ingest("DEMO_JSON"));
            assertThat(entered.await(5, TimeUnit.SECONDS)).isTrue();
            assertThatThrownBy(() -> ingestion.ingest("DEMO_JSON")).isInstanceOf(IngestionException.class)
                    .extracting("code").isEqualTo(IngestionError.ALREADY_RUNNING);
            release.countDown();
            assertThat(pending.get(5, TimeUnit.SECONDS).status()).isEqualTo(IngestionStatus.SUCCESS);
        } finally {
            release.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void handlesRateLimitAfterValidPageAsPartialWithoutClosingMissingListings() {
        ingestion.ingest("DEMO_JSON");
        var source = sources.findByCode("DEMO_JSON").orElseThrow();
        var sample = SyntheticFixtures.board("json", 0).get(0);
        var result = service(adapter("DEMO_JSON", (cursor, limit) -> {
            if (cursor == null) return new JobPage(List.of(sample), "next", false);
            throw new IngestionException(IngestionError.RATE_LIMITED);
        })).ingest("DEMO_JSON");
        assertThat(result.status()).isEqualTo(IngestionStatus.PARTIAL);
        assertThat(result.error()).isEqualTo(IngestionError.RATE_LIMITED);
        assertThat(result.accepted()).isEqualTo(1);
        assertThat(catalog.findListing(source.id(), "json-1").orElseThrow().missingCount()).isZero();
    }

    @Test
    void handlesAccessDeniedWithoutRetryingOrPersisting() {
        var result = service(adapter("DEMO_JSON", (cursor, limit) -> {
            throw new IngestionException(IngestionError.ACCESS_DENIED);
        })).ingest("DEMO_JSON");
        assertThat(result.status()).isEqualTo(IngestionStatus.FAILED);
        assertThat(result.error()).isEqualTo(IngestionError.ACCESS_DENIED);
        assertThat(result.fetched()).isZero();
        assertThat(catalog.countJobs(true)).isZero();
    }

    @Test
    void marksKnownExpiredListingInactive() {
        var expired = new IncomingJob("expired", "Demo — expired", "Demo Studio", "06",
                JobLevel.INTERN, WorkMode.ONSITE, List.of(),
                "https://demo.invalid/jobs/expired", Instant.parse("2026-12-01T00:00:00Z"),
                Instant.parse("2026-12-19T00:00:00Z"));
        var result = service(new SyntheticJobSourceAdapter("DEMO_JSON", List.of(expired))).ingest("DEMO_JSON");
        assertThat(result.status()).isEqualTo(IngestionStatus.SUCCESS);
        var source = sources.findByCode("DEMO_JSON").orElseThrow();
        var listing = catalog.findListing(source.id(), "expired").orElseThrow();
        assertThat(listing.active()).isFalse();
        assertThat(catalog.findJob(listing.jobId()).orElseThrow().open()).isFalse();
    }

    @Test
    void rejectsDuplicateExternalIdsWithinSnapshot() {
        var sample = SyntheticFixtures.board("json", 0).get(0);
        var result = service(new SyntheticJobSourceAdapter("DEMO_JSON", List.of(sample, sample))).ingest("DEMO_JSON");
        assertThat(result.status()).isEqualTo(IngestionStatus.PARTIAL);
        assertThat(result.error()).isEqualTo(IngestionError.DUPLICATE_EXTERNAL_ID);
        assertThat(result.accepted()).isEqualTo(1);
        assertThat(result.rejected()).isEqualTo(1);
        assertThat(catalog.countJobs(true)).isEqualTo(1);
    }

    @Test
    void concurrentDifferentSourcesStillConvergeTo17Jobs() throws Exception {
        var executor = Executors.newFixedThreadPool(2);
        try {
            var json = executor.submit(() -> ingestion.ingest("DEMO_JSON"));
            var feed = executor.submit(() -> ingestion.ingest("DEMO_FEED"));
            assertThat(json.get(8, TimeUnit.SECONDS).status()).isEqualTo(IngestionStatus.SUCCESS);
            assertThat(feed.get(8, TimeUnit.SECONDS).status()).isEqualTo(IngestionStatus.SUCCESS);
            assertThat(catalog.countJobs(true)).isEqualTo(17);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void databaseRejectsCrossSourceRunAndRollsBackCatalogWrite() {
        var json = sources.findByCode("DEMO_JSON").orElseThrow();
        var feed = sources.findByCode("DEMO_FEED").orElseThrow();
        var foreignRun = runs.tryStart(feed.id(), CLOCK.instant()).orElseThrow();
        assertThatThrownBy(() -> catalog.applySnapshot(json.id(), foreignRun,
                List.of(SyntheticFixtures.board("json", 0).get(0)), true, CLOCK.instant()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(catalog.countJobs(true)).isZero();
        assertThat(catalog.findListing(json.id(), "json-0")).isEmpty();
    }

    @Test
    void rejectsEnablingUnverifiedSourceAtDatabaseBoundary() {
        assertThatThrownBy(() -> jdbc.update("UPDATE sources SET enabled = true WHERE code = 'JOOBLE_TR'"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private IngestionService service(JobSourceAdapter adapter) {
        return new IngestionService(sources, catalog, runs, leases, List.of(adapter), transactions, CLOCK,
                settings, retryPolicy, sleeper);
    }

    private JobSourceAdapter adapter(String code, BiFunction<String, Integer, JobPage> fetch) {
        return new JobSourceAdapter() {
            public String sourceCode() { return code; }
            public JobPage fetch(String cursor, int limit) { return fetch.apply(cursor, limit); }
        };
    }
}
