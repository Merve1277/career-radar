package com.careerradar.catalog;

import java.time.Instant;
import java.util.List;

public record NormalizedJob(String externalId, String title, String company, String normalizedTitle,
                     String normalizedCompany, String cityCode, JobLevel level, WorkMode workMode,
                     List<String> skills, String dedupKey, Instant postedAt, Instant expiresAt) {
    public NormalizedJob {
        skills = List.copyOf(skills);
    }
}
