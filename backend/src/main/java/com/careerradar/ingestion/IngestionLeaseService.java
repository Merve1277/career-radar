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
        return claim(source, scheduled, false, source.intervalMinutes());
    }

    @Transactional
    Claim claimJobicy(JobSource source, int minutes) {
        return claim(source, true, true, minutes);
    }

    private Claim claim(JobSource source, boolean scheduled, boolean live, int minutes) {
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
        if (current == null || !current.id().equals(source.id()) || !allowed(current, scheduled, live)) {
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
        var lease = new IngestionLease(source.id(), runId, state.dbNow(), minutes);
        repository.assign(lease, state.dbNow().plus(live ? Duration.ofMinutes(3) : settings.leaseDuration()));
        return new Claim(lease, null, null);
    }

    @Transactional
    void reserveAttempt(IngestionLease lease, String sourceCode, boolean scheduled, boolean retry) {
        reserve(lease, sourceCode, scheduled, retry, false, settings.dailyAttemptBudget(), 1);
    }

    @Transactional
    void reserveJobicy(IngestionLease lease, int budget, boolean retry, boolean first) {
        reserve(lease, "JOBICY", true, retry, true, budget, first ? 3 : 1);
    }

    private boolean allowed(JobSource source, boolean scheduled, boolean live) {
        if (live) return source.localJobicyAllowed();
        return source.syntheticIngestionAllowed() && (!scheduled || source.scheduledIngestionAllowed());
    }

    private void reserve(IngestionLease lease, String sourceCode, boolean scheduled, boolean retry, boolean live, int limit, int needed) {
        IngestionLeaseState state = requireOwner(lease);
        JobSource source = sources.findByCode(sourceCode).orElse(null);
        if (source == null || !source.id().equals(lease.sourceId()) || !allowed(source, scheduled, live)) {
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
        if (used + needed > limit) {
            throw new IngestionException(IngestionError.QUOTA_EXHAUSTED, nextUtcDay(state.dbNow()));
        }
        if (live) repository.reserveSlot(lease.sourceId());
        repository.reserve(lease, date, used + 1, state.dbNow().plus(live ? Duration.ofMinutes(3) : settings.leaseDuration()));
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
    void fenceJobicy(IngestionLease lease) {
        requireOwner(lease);
        sources.findByCode("JOBICY").filter(s -> s.id().equals(lease.sourceId()) && s.localJobicyAllowed())
                .orElseThrow(() -> new IngestionException(IngestionError.SOURCE_NOT_ALLOWED));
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
            if (error == IngestionError.NETWORK_FAILURE || error == IngestionError.UPSTREAM_UNAVAILABLE
                    || error == IngestionError.TIMEOUT) nextRun = retryAt;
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
