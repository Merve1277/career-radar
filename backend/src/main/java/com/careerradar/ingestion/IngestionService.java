package com.careerradar.ingestion;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.careerradar.catalog.CatalogService;
import com.careerradar.catalog.IncomingJob;
import com.careerradar.catalog.JobSource;
import com.careerradar.catalog.SourceRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class IngestionService {
    private static final Logger LOG = LoggerFactory.getLogger(IngestionService.class);
    private static final int PAGE_SIZE = 100;
    private static final int MAX_PAGES = 20;

    private final SourceRegistry sources;
    private final CatalogService catalog;
    private final IngestionRunRepository runs;
    private final IngestionLeaseService leases;
    private final Map<String, JobSourceAdapter> adapters;
    private final TransactionTemplate transactions;
    private final Clock clock;
    private final IngestionSettings settings;
    private final RetryPolicy retryPolicy;
    private final RetrySleeper sleeper;

    IngestionService(SourceRegistry sources, CatalogService catalog, IngestionRunRepository runs,
                     IngestionLeaseService leases, List<JobSourceAdapter> adapters,
                     PlatformTransactionManager transactionManager, Clock clock,
                     IngestionSettings settings, RetryPolicy retryPolicy, RetrySleeper sleeper) {
        this.sources = sources;
        this.catalog = catalog;
        this.runs = runs;
        this.leases = leases;
        this.adapters = new HashMap<>();
        for (JobSourceAdapter adapter : adapters) {
            if (this.adapters.putIfAbsent(adapter.sourceCode(), adapter) != null) {
                throw new IllegalStateException("DUPLICATE_ADAPTER");
            }
        }
        this.transactions = new TransactionTemplate(transactionManager);
        this.clock = clock;
        this.settings = settings;
        this.retryPolicy = retryPolicy;
        this.sleeper = sleeper;
    }

    public IngestionRun ingest(String sourceCode) {
        JobSource source = getSource(sourceCode);
        if (!source.syntheticIngestionAllowed()) {
            throw new IngestionException(IngestionError.SOURCE_NOT_ALLOWED);
        }
        JobSourceAdapter adapter = adapters.get(sourceCode);
        if (adapter == null) {
            throw new IngestionException(IngestionError.ADAPTER_NOT_FOUND);
        }
        var claim = leases.claim(source, false);
        if (claim.lease() == null) {
            throw new IngestionException(claim.error(), claim.retryAt());
        }
        return execute(source, adapter, claim.lease(), false);
    }

    Optional<IngestionRun> ingestScheduled(String sourceCode) {
        JobSource source = getSource(sourceCode);
        JobSourceAdapter adapter = adapters.get(sourceCode);
        if (!source.scheduledIngestionAllowed() || adapter == null || !adapter.supportsScheduledIngestion()) {
            return Optional.empty();
        }
        var claim = leases.claim(source, true);
        if (claim.lease() == null) {
            return Optional.empty();
        }
        return Optional.of(execute(source, adapter, claim.lease(), true));
    }

    public List<IngestionRun> history(String sourceCode) {
        return runs.findBySource(getSource(sourceCode).id());
    }

    private JobSource getSource(String code) {
        return sources.findByCode(code).orElseThrow(() -> new IngestionException(IngestionError.SOURCE_NOT_FOUND));
    }

    private IngestionRun execute(JobSource source, JobSourceAdapter adapter, IngestionLease lease, boolean scheduled) {
        Snapshot snapshot;
        try {
            snapshot = fetch(source.code(), adapter, lease, scheduled);
        } catch (IngestionException failure) {
            if (failure.code() == IngestionError.LEASE_LOST) {
                recoverLeaseLoss();
                throw failure;
            }
            snapshot = new Snapshot(List.of(), false, failure.code(), failure.retryAt());
        } catch (RuntimeException failure) {
            snapshot = new Snapshot(List.of(), false, IngestionError.PERSISTENCE_FAILED, null);
        }
        // When a retry sleep or fetch was interrupted, finish safely before restoring the interrupt flag.
        boolean interrupted = Thread.interrupted();
        if (interrupted) {
            snapshot = new Snapshot(snapshot.records(), false, IngestionError.INTERRUPTED, null);
        }
        try {
            IngestionRun result = commitSnapshot(source, lease, snapshot, scheduled);
            logResult(source, result);
            return result;
        } finally {
            if (interrupted) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private IngestionRun commitSnapshot(JobSource source, IngestionLease lease, Snapshot snapshot, boolean scheduled) {
        try {
            return transactions.execute(transaction -> {
                leases.fence(lease, source.code(), scheduled);
                if (snapshot.records().isEmpty() || abortWithoutWrites(snapshot.error())) {
                    return leases.finish(lease, IngestionStatus.FAILED, snapshot.records().size(), 0, 0,
                            snapshot.error() == null ? IngestionError.EMPTY_SNAPSHOT : snapshot.error(), snapshot.retryAt());
                }
                var written = catalog.applySnapshot(source.id(), lease.runId(), snapshot.records(),
                        snapshot.complete(), clock.instant(), scheduled);
                IngestionError error = snapshot.error();
                if (error == null && written.errorCode() != null) {
                    error = IngestionError.valueOf(written.errorCode());
                }
                return leases.finish(lease, written.complete() ? IngestionStatus.SUCCESS : IngestionStatus.PARTIAL,
                        snapshot.records().size(), written.accepted(), written.rejected(), error, snapshot.retryAt());
            });
        } catch (IngestionException failure) {
            if (failure.code() == IngestionError.LEASE_LOST) {
                recoverLeaseLoss();
                throw failure;
            }
            return failOwnedRun(lease, snapshot, failure.code());
        } catch (RuntimeException failed) {
            // Catalog transaction has rolled back. A stale owner must never finish the replacement run.
            return failOwnedRun(lease, snapshot, IngestionError.PERSISTENCE_FAILED);
        }
    }

    private IngestionRun failOwnedRun(IngestionLease lease, Snapshot snapshot, IngestionError error) {
        try {
            return transactions.execute(transaction -> leases.finish(lease, IngestionStatus.FAILED,
                    snapshot.records().size(), 0, 0, error, snapshot.retryAt()));
        } catch (IngestionException failure) {
            if (failure.code() == IngestionError.LEASE_LOST) {
                recoverLeaseLoss();
            }
            throw failure;
        } catch (RuntimeException unavailable) {
            throw new IngestionException(IngestionError.PERSISTENCE_FAILED);
        }
    }

    private void recoverLeaseLoss() {
        try {
            leases.recoverExpired();
        } catch (RuntimeException unavailable) {
            LOG.atWarn().addKeyValue("errorCode", "RECOVERY_STORAGE_UNAVAILABLE").log("Lease recovery deferred");
        }
    }

    private boolean abortWithoutWrites(IngestionError error) {
        return error == IngestionError.INTERRUPTED || error == IngestionError.SOURCE_NOT_ALLOWED
                || error == IngestionError.PERSISTENCE_FAILED || error == IngestionError.ACCESS_DENIED;
    }

    private void logResult(JobSource source, IngestionRun result) {
        LOG.atInfo().addKeyValue("runId", result.id()).addKeyValue("sourceCode", source.code())
                .addKeyValue("status", result.status()).addKeyValue("durationMs", result.durationMs())
                .addKeyValue("attempts", result.attempts()).addKeyValue("retries", result.retries())
                .addKeyValue("fetched", result.fetched()).addKeyValue("processed", result.processed())
                .addKeyValue("accepted", result.accepted()).addKeyValue("rejected", result.rejected())
                .addKeyValue("errorCode", result.error()).log("Ingestion completed");
    }

    private Snapshot fetch(String code, JobSourceAdapter adapter, IngestionLease lease, boolean scheduled) {
        List<IncomingJob> records = new ArrayList<>();
        var visitedCursors = new HashSet<String>();
        String cursor = null;
        for (int pageNumber = 0; pageNumber < MAX_PAGES; pageNumber++) {
            JobPage page;
            try {
                page = fetchWithRetry(code, adapter, cursor, lease, scheduled);
            } catch (IngestionException failed) {
                if (failed.code() == IngestionError.LEASE_LOST) throw failed;
                return new Snapshot(records, false, failed.code(), failed.retryAt());
            }
            if (Thread.currentThread().isInterrupted()) {
                return new Snapshot(records, false, IngestionError.INTERRUPTED, null);
            }
            if (page == null || page.records().size() > PAGE_SIZE
                    || (page.complete() && page.nextCursor() != null)
                    || (!page.complete() && page.records().isEmpty())) {
                return new Snapshot(records, false, IngestionError.INVALID_PAGE, null);
            }
            records.addAll(page.records());
            leases.recordFetched(lease, records.size());
            if (page.complete()) {
                return new Snapshot(records, true, records.isEmpty() ? IngestionError.EMPTY_SNAPSHOT : null, null);
            }
            String next = page.nextCursor();
            if (next == null || next.isBlank() || next.length() > 500 || !visitedCursors.add(next)) {
                return new Snapshot(records, false, IngestionError.INVALID_CURSOR, null);
            }
            cursor = next;
        }
        return new Snapshot(records, false, IngestionError.PAGE_LIMIT, null);
    }

    private JobPage fetchWithRetry(String code, JobSourceAdapter adapter, String cursor,
                                   IngestionLease lease, boolean scheduled) {
        for (int retry = 0; ; retry++) {
            if (Thread.currentThread().isInterrupted()) {
                throw new IngestionException(IngestionError.INTERRUPTED);
            }
            leases.reserveAttempt(lease, code, scheduled, retry > 0);
            if (Thread.currentThread().isInterrupted()) {
                throw new IngestionException(IngestionError.INTERRUPTED);
            }
            try {
                return adapter.fetch(cursor, PAGE_SIZE);
            } catch (IngestionException failure) {
                if (Thread.currentThread().isInterrupted()) {
                    throw new IngestionException(IngestionError.INTERRUPTED);
                }
                if (!retryPolicy.canRetry(failure.code(), retry)) {
                    throw failure;
                }
                Instant now = leases.renew(lease);
                Duration delay = retryPolicy.delay(retry);
                if (failure.retryAt() != null && failure.retryAt().isAfter(now)) {
                    Duration requested = Duration.between(now, failure.retryAt());
                    if (requested.compareTo(settings.maxBackoff()) > 0) {
                        throw failure; // Persist the future retry time; never shorten Retry-After.
                    }
                    if (requested.compareTo(delay) > 0) delay = requested;
                }
                LOG.atInfo().addKeyValue("runId", lease.runId()).addKeyValue("sourceCode", code)
                        .addKeyValue("retry", retry + 1).addKeyValue("delayMs", delay.toMillis())
                        .addKeyValue("errorCode", failure.code()).log("Ingestion page retry");
                try {
                    sleeper.sleep(delay);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IngestionException(IngestionError.INTERRUPTED);
                }
            } catch (RuntimeException failure) {
                throw new IngestionException(Thread.currentThread().isInterrupted()
                        ? IngestionError.INTERRUPTED : IngestionError.FETCH_FAILED);
            }
        }
    }

    private record Snapshot(List<IncomingJob> records, boolean complete, IngestionError error, Instant retryAt) {
    }
}
