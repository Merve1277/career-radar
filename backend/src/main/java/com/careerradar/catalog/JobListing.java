package com.careerradar.catalog;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record JobListing(UUID id, UUID sourceId, String externalId, UUID jobId, boolean demo,
                         String title, String company, String cityCode, JobLevel level,
                         WorkMode workMode, List<String> skills, String applyUrl,
                         Instant postedAt, Instant expiresAt, boolean active, int missingCount,
                         Instant lastSeenAt) {
    public JobListing {
        skills = List.copyOf(skills);
    }
}
