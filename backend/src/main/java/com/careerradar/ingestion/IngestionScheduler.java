package com.careerradar.ingestion;

import com.careerradar.catalog.SourceRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

class IngestionScheduler {
    private static final Logger LOG = LoggerFactory.getLogger(IngestionScheduler.class);
    private final SourceRegistry sources;
    private final IngestionService ingestion;
    private final IngestionLeaseService leases;

    IngestionScheduler(SourceRegistry sources, IngestionService ingestion, IngestionLeaseService leases) {
        this.sources = sources;
        this.ingestion = ingestion;
        this.leases = leases;
    }

    @Scheduled(fixedDelayString = "${careerradar.ingestion.scheduler.poll-ms:60000}",
            initialDelayString = "${careerradar.ingestion.scheduler.initial-delay-ms:60000}")
    public void tick() {
        try {
            leases.recoverExpired();
            for (var source : sources.findAll()) {
                if (!source.scheduledIngestionAllowed()) continue;
                try {
                    ingestion.ingestScheduled(source.code());
                } catch (IngestionException failure) {
                    LOG.atWarn().addKeyValue("sourceCode", source.code()).addKeyValue("errorCode", failure.code())
                            .log("Scheduled ingestion unavailable");
                } catch (RuntimeException failure) {
                    LOG.atWarn().addKeyValue("sourceCode", source.code()).addKeyValue("errorCode", "SCHEDULER_FAILURE")
                            .log("Scheduled ingestion unavailable");
                }
            }
        } catch (RuntimeException failure) {
            LOG.atWarn().addKeyValue("errorCode", "SCHEDULER_STORAGE_UNAVAILABLE").log("Scheduler tick failed");
        }
    }
}
