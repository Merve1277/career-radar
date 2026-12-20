package com.careerradar.ingestion.jooble;

import java.time.Instant;

/** Deliberately carries a fixed code, never a response body, URI, or underlying exception. */
public final class JoobleException extends RuntimeException {
    private final JoobleError code;
    private final Instant retryAt;

    public JoobleException(JoobleError code) {
        this(code, null);
    }

    JoobleException(JoobleError code, Instant retryAt) {
        super(code.name());
        this.code = code;
        this.retryAt = retryAt;
    }

    public JoobleError code() {
        return code;
    }

    public Instant retryAt() {
        return retryAt;
    }
}
