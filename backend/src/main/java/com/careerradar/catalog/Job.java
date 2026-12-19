package com.careerradar.catalog;

import java.time.Instant;
import java.util.UUID;

public record Job(UUID id, boolean demo, String dedupKey, Instant firstPublishedAt, Instant closedAt) {
    public boolean open() {
        return closedAt == null;
    }
}
