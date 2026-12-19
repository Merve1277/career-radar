package com.careerradar.ingestion;

import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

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
    private final Map<String, JobSourceAdapter> adapters;
    private final TransactionTemplate transactions;
    private final Clock clock;

    IngestionService(SourceRegistry sources, CatalogService catalog, IngestionRunRepository runs,
                     List<JobSourceAdapter> adapters, PlatformTransactionManager transactionManager,
                     Clock clock) {
        this.sources = sources;
        this.catalog = catalog;
        this.runs = runs;
        this.adapters = new HashMap<>();
        for (JobSourceAdapter adapter : adapters) {
            if (this.adapters.putIfAbsent(adapter.sourceCode(), adapter) != null) {
                throw new IllegalStateException("DUPLICATE_ADAPTER");
            }
        }
        this.transactions = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    public IngestionRun ingest(String sourceCode) {
        JobSource source = sources.findByCode(sourceCode)
                .orElseThrow(() -> new IngestionException(IngestionError.SOURCE_NOT_FOUND));
        if (!source.syntheticIngestionAllowed()) {
            throw new IngestionException(IngestionError.SOURCE_NOT_ALLOWED);
        }
        JobSourceAdapter adapter = adapters.get(source.code());
        if (adapter == null) {
            throw new IngestionException(IngestionError.ADAPTER_NOT_FOUND);
        }
        UUID runId = runs.tryStart(source.id(), clock.instant())
                .orElseThrow(() -> new IngestionException(IngestionError.ALREADY_RUNNING));

        Snapshot snapshot = fetch(adapter);
        IngestionRun result;
        try {
            result = transactions.execute(transaction -> {
                if (snapshot.records().isEmpty()) {
                    return runs.finish(runId, clock.instant(), IngestionStatus.FAILED, 0, 0, 0,
                            snapshot.error() == null ? IngestionError.EMPTY_SNAPSHOT : snapshot.error());
                }
                var written = catalog.applySnapshot(source.id(), runId, snapshot.records(),
                        snapshot.complete(), clock.instant());
                IngestionError error = snapshot.error();
                if (error == null && written.errorCode() != null) {
                    error = IngestionError.valueOf(written.errorCode());
                }
                return runs.finish(runId, clock.instant(),
                        written.complete() ? IngestionStatus.SUCCESS : IngestionStatus.PARTIAL,
                        snapshot.records().size(), written.accepted(), written.rejected(), error);
            });
        } catch (RuntimeException failed) {
            // The write transaction has rolled back. Do not log provider data or exception details.
            result = runs.finish(runId, clock.instant(), IngestionStatus.FAILED, snapshot.records().size(),
                    0, 0, IngestionError.PERSISTENCE_FAILED);
        }
        LOG.atInfo().addKeyValue("runId", result.id()).addKeyValue("sourceCode", source.code())
                .addKeyValue("status", result.status()).addKeyValue("fetched", result.fetched())
                .addKeyValue("accepted", result.accepted()).addKeyValue("rejected", result.rejected())
                .addKeyValue("errorCode", result.error()).log("Ingestion completed");
        return result;
    }

    public List<IngestionRun> history(String sourceCode) {
        JobSource source = sources.findByCode(sourceCode)
                .orElseThrow(() -> new IngestionException(IngestionError.SOURCE_NOT_FOUND));
        return runs.findBySource(source.id());
    }

    private Snapshot fetch(JobSourceAdapter adapter) {
        List<IncomingJob> records = new ArrayList<>();
        var visitedCursors = new HashSet<String>();
        String cursor = null;
        for (int pageNumber = 0; pageNumber < MAX_PAGES; pageNumber++) {
            JobPage page;
            try {
                page = adapter.fetch(cursor, PAGE_SIZE);
            } catch (IngestionException failed) {
                return new Snapshot(records, false, failed.code());
            } catch (RuntimeException failed) {
                return new Snapshot(records, false, IngestionError.FETCH_FAILED);
            }
            if (page == null || page.records().size() > PAGE_SIZE
                    || (page.complete() && page.nextCursor() != null)
                    || (!page.complete() && page.records().isEmpty())) {
                return new Snapshot(records, false, IngestionError.INVALID_PAGE);
            }
            records.addAll(page.records());
            if (page.complete()) {
                return new Snapshot(records, true, records.isEmpty() ? IngestionError.EMPTY_SNAPSHOT : null);
            }
            String next = page.nextCursor();
            if (next == null || next.isBlank() || next.length() > 500 || !visitedCursors.add(next)) {
                return new Snapshot(records, false, IngestionError.INVALID_CURSOR);
            }
            cursor = next;
        }
        return new Snapshot(records, false, IngestionError.PAGE_LIMIT);
    }

    private record Snapshot(List<IncomingJob> records, boolean complete, IngestionError error) {
    }
}
