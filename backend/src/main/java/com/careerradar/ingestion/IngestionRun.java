package com.careerradar.ingestion;

import java.time.Instant;
import java.util.UUID;

public record IngestionRun(UUID id, UUID sourceId, Instant startedAt, Instant finishedAt,
                           IngestionStatus status, int fetched, int accepted, int rejected,
                           IngestionError error, int attempts, int retries, Long durationMs) {
    public int processed() {
        return accepted + rejected;
    }
}
