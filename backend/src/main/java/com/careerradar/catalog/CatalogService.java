package com.careerradar.catalog;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogService {
    private final SourceRegistry sources;
    private final JobRepository jobs;
    private final ListingRepository listings;
    private final JobNormalizer normalizer;
    private final JdbcTemplate jdbc;

    CatalogService(SourceRegistry sources, JobRepository jobs, ListingRepository listings,
                   JobNormalizer normalizer, JdbcTemplate jdbc) {
        this.sources = sources;
        this.jobs = jobs;
        this.listings = listings;
        this.normalizer = normalizer;
        this.jdbc = jdbc;
    }

    // Serialize small synthetic catalog snapshots so cross-source closure and identity remain consistent.
    @Transactional
    public CatalogWriteResult applySnapshot(UUID sourceId, UUID runId, List<IncomingJob> records,
                                           boolean complete, Instant instant) {
        return applySnapshot(sourceId, runId, records, complete, instant, false);
    }

    @Transactional
    public CatalogWriteResult applySnapshot(UUID sourceId, UUID runId, List<IncomingJob> records,
                                           boolean complete, Instant instant, boolean scheduled) {
        jdbc.execute("SELECT pg_advisory_xact_lock(730021)");
        JobSource source = sources.lockById(sourceId).orElseThrow();
        if (!source.syntheticIngestionAllowed() || (scheduled && !source.scheduledIngestionAllowed())) {
            throw new IllegalStateException("SOURCE_NOT_ALLOWED");
        }
        var now = instant.atOffset(ZoneOffset.UTC);
        var changedJobs = new HashSet<UUID>();
        var seenIds = new HashSet<String>();
        int accepted = 0;
        int rejected = 0;
        String error = null;
        for (IncomingJob raw : records) {
            NormalizedJob normalized;
            try {
                normalized = normalizer.normalize(raw);
            } catch (IllegalArgumentException invalid) {
                rejected++;
                error = "INVALID_RECORD";
                continue;
            }
            if (!seenIds.add(normalized.externalId())) {
                rejected++;
                error = "DUPLICATE_EXTERNAL_ID";
                continue;
            }
            var existing = listings.find(sourceId, normalized.externalId());
            UUID jobId;
            if (existing.isPresent()) {
                jobId = existing.get().jobId();
                Job original = jobs.find(jobId).orElseThrow();
                if (!Objects.equals(original.dedupKey(), normalized.dedupKey())
                        || !normalizer.fold(existing.get().company()).equals(normalized.normalizedCompany())) {
                    rejected++;
                    error = "IDENTITY_CONFLICT";
                    continue;
                }
            } else {
                jobId = jobs.findOrCreate(source.demo(), normalized.dedupKey(), now);
            }
            listings.upsert(source, jobId, runId, normalized, now);
            changedJobs.add(jobId);
            accepted++;
        }
        changedJobs.addAll(listings.closeExpired(sourceId, now));
        boolean successful = complete && rejected == 0 && !records.isEmpty();
        if (successful) {
            changedJobs.addAll(listings.markMissing(sourceId, runId, now));
            sources.recordSuccess(sourceId, now);
        }
        changedJobs.forEach(id -> jobs.refreshClosure(id, now));
        return new CatalogWriteResult(accepted, rejected, successful, error);
    }

    @Transactional(readOnly = true)
    public Optional<JobListing> findListing(UUID sourceId, String externalId) {
        return listings.find(sourceId, externalId);
    }

    @Transactional(readOnly = true)
    public Optional<Job> findJob(UUID id) {
        return jobs.find(id);
    }

    @Transactional(readOnly = true)
    public long countJobs(boolean demo) {
        return jobs.count(demo);
    }
}
