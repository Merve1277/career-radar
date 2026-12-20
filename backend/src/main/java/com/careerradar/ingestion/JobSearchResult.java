package com.careerradar.ingestion;

import java.util.List;

public record JobSearchResult(long totalCount, int page, int size, List<JobSearchHit> jobs) {
    public JobSearchResult {
        jobs = List.copyOf(jobs);
    }

    @Override
    public String toString() {
        return "JobSearchResult[totalCount=" + totalCount + ", page=" + page + ", size=" + size + "]";
    }
}
