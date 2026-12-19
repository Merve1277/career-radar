package com.careerradar.ingestion;

public final class IngestionException extends RuntimeException {
    private final IngestionError code;

    public IngestionException(IngestionError code) {
        super(code.name());
        this.code = code;
    }

    public IngestionError code() {
        return code;
    }
}
