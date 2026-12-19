package com.careerradar.ingestion.jooble;

import java.time.Instant;
import java.util.UUID;

interface JoobleQuota {
    void reserve(UUID sourceId, Instant now);

    void rateLimited(UUID sourceId, Instant retryAt);

    void accessDenied(UUID sourceId);
}
