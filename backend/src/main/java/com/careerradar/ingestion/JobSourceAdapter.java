package com.careerradar.ingestion;

/** Reads a bounded page of a single source. Implementations must not persist records. */
public interface JobSourceAdapter {
    String sourceCode();

    default boolean supportsScheduledIngestion() {
        return false;
    }

    JobPage fetch(String cursor, int limit);
}
