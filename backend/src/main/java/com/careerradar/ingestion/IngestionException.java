package com.careerradar.ingestion;

import java.time.Instant;

/** A safe error code and optional absolute retry hint; no provider payload or throwable. */
public final class IngestionException extends RuntimeException {
    private final IngestionError code;
    private final Instant retryAt;

    public IngestionException(IngestionError code) {
        this(code, null);
    }

    public IngestionException(IngestionError code, Instant retryAt) {
        super(code.name());
        this.code = code;
        this.retryAt = retryAt;
    }

    public IngestionError code() {
        return code;
    }

    public Instant retryAt() {
        return retryAt;
    }
}
