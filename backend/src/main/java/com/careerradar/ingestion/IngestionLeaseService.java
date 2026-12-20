package com.careerradar.ingestion;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import com.careerradar.catalog.JobSource;
import com.careerradar.catalog.SourceRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** All ownership decisions use the PostgreSQL clock while the source-state row is locked. */
@Service
class IngestionLeaseService {
    private static final Logger LOG = LoggerFactory.getLogger(IngestionLeaseService.class);

    private final IngestionLeaseRepository repository;
    private final IngestionRunRepository runs;
    private final IngestionSettings settings;
    private final SourceRegistry sources;

    IngestionLeaseService(IngestionLeaseRepository repository, IngestionRunRepository runs,
                          IngestionSettings settings, SourceRegistry sources) {
        this.repository = repository;
        this.runs = runs;
        this.settings = settings;
        this.sources = sources;
    }

    @Transactional
    Claim claim(JobSource source, boolean scheduled) {
        IngestionLeaseState state = repository.lockOrCreate(source.id());
        if (state.hasActiveLease()) {
            return Claim.rejected(IngestionError.ALREADY_RUNNING, null);
        }
        if (state.token() != null) {
            recover(state, IngestionError.LEASE_EXPIRED);
            state = repository.lock(source.id());
        } else {
            // A legacy or externally interrupted run without an active lease cannot own writes.
            runs.recoverRunning(source.id(), state.dbNow(), IngestionError.INTERRUPTED)
                    .forEach(IngestionLeaseService::logRecovered);
        }
        JobSource current = sources.findByCode(source.code()).orElse(null);
        if (current == null || !current.id().equals(source.id()) || !current.syntheticIngestionAllowed()
                || (scheduled && !current.scheduledIngestionAllowed())) {
            return Claim.rejected(IngestionError.SOURCE_NOT_ALLOWED, null);
        }
        if (state.accessDenied()) {
            return Claim.rejected(IngestionError.ACCESS_DENIED, null);
        }
        if (state.blockedUntil() != null && state.blockedUntil().isAfter(state.dbNow())) {
            return Claim.rejected(IngestionError.RATE_LIMITED, state.blockedUntil());
        }
        if (scheduled && state.nextRunAt() != null && state.nextRunAt().isAfter(state.dbNow())) {
            return Claim.rejected(IngestionError.NOT_DUE, state.nextRunAt());
        }
        UUID runId = runs.tryStart(source.id(), state.dbNow())
                .orElseThrow(() -> new IngestionException(IngestionError.ALREADY_RUNNING));
        var lease = new IngestionLease(source.id(), runId, state.dbNow(), current.intervalMinutes());
        repository.assign(lease, state.dbNow().plus(settings.leaseDuration()));
        return new Claim(lease, null, null);
    }

    @Transactional
    void reserveAttempt(IngestionLease lease, String sourceCode, boolean scheduled, boolean retry) {
        IngestionLeaseState state = requireOwner(lease);
        JobSource source = sources.findByCode(sourceCode).orElse(null);
        if (source == null || !source.id().equals(lease.sourceId()) || !source.syntheticIngestionAllowed()
                || (scheduled && !source.scheduledIngestionAllowed())) {
            throw new IngestionException(IngestionError.SOURCE_NOT_ALLOWED);
        }
        if (state.accessDenied()) {
            throw new IngestionException(IngestionError.ACCESS_DENIED);
        }
        if (state.blockedUntil() != null && state.blockedUntil().isAfter(state.dbNow())) {
            throw new IngestionException(IngestionError.RATE_LIMITED, state.blockedUntil());
        }
        var date = state.dbNow().atOffset(ZoneOffset.UTC).toLocalDate();
        int used = date.equals(state.utcDate()) ? state.attempts() : 0;
        if (state.utcDate() != null && state.utcDate().isAfter(date)) {
            throw new IngestionException(IngestionError.QUOTA_EXHAUSTED,
                    state.utcDate().plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC));
        }
        if (used >= settings.dailyAttemptBudget()) {
            throw new IngestionException(IngestionError.QUOTA_EXHAUSTED, nextUtcDay(state.dbNow()));
        }
        repository.reserve(lease, date, used + 1, state.dbNow().plus(settings.leaseDuration()));
        runs.recordAttempt(lease.runId(), retry);
    }

    @Transactional
    Instant renew(IngestionLease lease) {
        IngestionLeaseState state = requireOwner(lease);
        repository.renew(lease, state.dbNow().plus(settings.leaseDuration()));
        return state.dbNow();
    }

    @Transactional
    void recordFetched(IngestionLease lease, int fetched) {
        IngestionLeaseState state = requireOwner(lease);
        runs.recordFetched(lease.runId(), fetched);
        repository.renew(lease, state.dbNow().plus(settings.leaseDuration()));
    }

    /** Must be called within the transaction that will write the catalog and finish the run. */
    @Transactional(propagation = Propagation.MANDATORY)
    void fence(IngestionLease lease, String sourceCode, boolean scheduled) {
        requireOwner(lease);
        JobSource current = sources.findByCode(sourceCode).orElse(null);
        if (current == null || !current.id().equals(lease.sourceId()) || !current.syntheticIngestionAllowed()
                || (scheduled && !current.scheduledIngestionAllowed())) {
            throw new IngestionException(IngestionError.SOURCE_NOT_ALLOWED);
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    IngestionRun finish(IngestionLease lease, IngestionStatus status, int fetched,
                        int accepted, int rejected, IngestionError error, Instant retryAt) {
        IngestionLeaseState state = requireOwner(lease);
        Instant now = state.dbNow();
        Instant nextRun = now.plus(Duration.ofMinutes(lease.intervalMinutes()));
        Instant blockedUntil = null;
        if (error == IngestionError.RATE_LIMITED || error == IngestionError.QUOTA_EXHAUSTED) {
            blockedUntil = retryAt != null && retryAt.isAfter(now) ? retryAt : nextUtcDay(now);
        } else if (retryAt != null && retryAt.isAfter(now)) {
            blockedUntil = retryAt;
        }
        if (blockedUntil != null && blockedUntil.isAfter(nextRun)) {
            nextRun = blockedUntil;
        }
        IngestionRun result = runs.finish(lease.runId(), now, status, fetched, accepted, rejected, error);
        repository.release(lease.sourceId(), nextRun, blockedUntil, error == IngestionError.ACCESS_DENIED);
        return result;
    }

    @Transactional
    int recoverExpired() {
        int recovered = 0;
        for (UUID sourceId : repository.lockExpired()) {
            IngestionLeaseState state = repository.lock(sourceId);
            if (state.token() != null && !state.hasActiveLease()) {
                recover(state, IngestionError.LEASE_EXPIRED);
                recovered++;
            }
        }
        return recovered;
    }

    private void recover(IngestionLeaseState state, IngestionError error) {
        runs.recoverRunning(state.sourceId(), state.dbNow(), error).forEach(IngestionLeaseService::logRecovered);
        repository.release(state.sourceId(), state.dbNow(), null, false);
    }

    private static void logRecovered(IngestionRun run) {
        LOG.atWarn().addKeyValue("runId", run.id()).addKeyValue("sourceId", run.sourceId())
                .addKeyValue("status", run.status()).addKeyValue("durationMs", run.durationMs())
                .addKeyValue("attempts", run.attempts()).addKeyValue("fetched", run.fetched())
                .addKeyValue("errorCode", run.error()).log("Interrupted ingestion recovered");
    }

    private IngestionLeaseState requireOwner(IngestionLease lease) {
        IngestionLeaseState state = repository.lock(lease.sourceId());
        if (!lease.runId().equals(state.token()) || !state.hasActiveLease()) {
            throw new IngestionException(IngestionError.LEASE_LOST);
        }
        return state;
    }

    private Instant nextUtcDay(Instant now) {
        return now.atOffset(ZoneOffset.UTC).toLocalDate().plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
    }

    record Claim(IngestionLease lease, IngestionError error, Instant retryAt) {
        static Claim rejected(IngestionError error, Instant retryAt) {
            return new Claim(null, error, retryAt);
        }
    }
}
