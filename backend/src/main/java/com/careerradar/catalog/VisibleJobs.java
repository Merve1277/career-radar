package com.careerradar.catalog;

/** Shared visibility and deterministic listing selection for public catalog reads. */
final class VisibleJobs {
    private VisibleJobs() {}

    static boolean permits(JobSource source) {
        return ("DEMO_JSON".equals(source.code()) || "DEMO_FEED".equals(source.code()))
                && source.syntheticIngestionAllowed();
    }

    static final String SQL = """
                WITH visible AS (
                    SELECT DISTINCT ON (j.id) j.id, l.id AS listing_id, j.first_published_at, l.title, l.company,
                        l.city_code, l.level, l.work_mode, l.employment_type, l.skills,
                        l.normalized_title, l.normalized_company, l.last_seen_at, s.code, j.is_demo, l.apply_url, l.region, l.eligibility, l.source_levels, l.source_types, l.verified_at
                    FROM jobs j JOIN listings l ON l.job_id = j.id JOIN sources s ON s.id = l.source_id
                    WHERE (j.is_demo OR (s.code='JOBICY' AND l.availability='ACTIVE')) AND j.closed_at IS NULL AND l.active AND s.code IN (:allowed)
                      AND (l.expires_at IS NULL OR l.expires_at > CURRENT_TIMESTAMP)
                    ORDER BY j.id, l.last_seen_at DESC, l.id DESC
                )
                """;
}
