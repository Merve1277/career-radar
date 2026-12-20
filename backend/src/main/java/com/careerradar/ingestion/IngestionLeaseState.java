package com.careerradar.ingestion;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

record IngestionLeaseState(UUID sourceId, UUID token, Instant leaseUntil, Instant nextRunAt,
                           Instant blockedUntil, boolean accessDenied, LocalDate utcDate,
                           int attempts, Instant dbNow) {
    boolean hasActiveLease() {
        return token != null && leaseUntil.isAfter(dbNow);
    }
}
