package com.careerradar.ingestion;

/** Query-based sources cannot participate in full-catalog closure or snapshot ingestion. */
public interface JobSearchAdapter {
    String sourceCode();

    JobSearchResult search(JobSearchQuery query);
}
