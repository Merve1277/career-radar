package com.careerradar.catalog;

import java.time.Instant;
import java.util.List;

/** Provider-neutral record. A deduplication URL must identify an individual posting. */
public record IncomingJob(String externalId, String title, String company, String cityCode,
                          JobLevel level, WorkMode workMode, List<String> skills,
                          String deduplicationUrl, Instant postedAt, Instant expiresAt) {
}
