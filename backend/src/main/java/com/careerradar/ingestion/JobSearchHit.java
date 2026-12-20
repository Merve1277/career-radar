package com.careerradar.ingestion;

import com.careerradar.catalog.NormalizedJob;

/** Transient result only. The provider link is preserved and must not be fetched by the server. */
public record JobSearchHit(NormalizedJob job, String location, String applyUrl,
                           String sourceCode, String originalSource) {
    @Override
    public String toString() {
        return "JobSearchHit[redacted]";
    }
}
