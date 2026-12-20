package com.careerradar.ingestion;

import java.time.Instant;
import java.util.UUID;

/** The run ID is also the fencing token. */
record IngestionLease(UUID sourceId, UUID runId, Instant startedAt, int intervalMinutes) {
}
