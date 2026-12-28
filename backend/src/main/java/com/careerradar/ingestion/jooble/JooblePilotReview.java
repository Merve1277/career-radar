package com.careerradar.ingestion.jooble;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.careerradar.ingestion.JobSearchQuery;
import com.careerradar.ingestion.JobSearchResult;

/**
 * Offline review of already validated JoobleSearchAdapter output. No transport, persistence,
 * scheduler or Spring registration. The summary is not permission to publish.
 */
final class JooblePilotReview {
    static final List<JobSearchQuery> PLAN = List.of(
            new JobSearchQuery("yazılım stajyeri", "İstanbul", 1, 10),
            new JobSearchQuery("junior java", "Ankara", 1, 10),
            new JobSearchQuery("yeni mezun yazılım", "İzmir", 1, 10));

    record Summary(int pages, int returned, int unique, int repeated, int missingOriginalSource,
                   int missingLocation, int mappedCities, int emptyPages) {}

    private JooblePilotReview() {}

    static Summary summarize(List<JobSearchResult> pages) {
        if (pages.isEmpty() || pages.size() > PLAN.size()) throw invalid();
        Set<String> seen = new HashSet<>();
        int returned = 0, missingSource = 0, missingLocation = 0, mapped = 0, empty = 0;
        for (int i = 0; i < pages.size(); i++) {
            var page = pages.get(i);
            var query = PLAN.get(i);
            if (page.page() != query.page() || page.size() != query.size()
                    || page.totalCount() < page.jobs().size() || page.jobs().size() > query.size()) throw invalid();
            if (page.jobs().isEmpty()) empty++;
            Set<String> current = new HashSet<>();
            for (var hit : page.jobs()) {
                var job = hit.job();
                if (!"JOOBLE_TR".equals(hit.sourceCode()) || job == null || job.externalId() == null
                        || !current.add(job.externalId()) || job.dedupKey() != null
                        || job.postedAt() != null || job.expiresAt() != null) throw invalid();
                // Preserve the URL exactly, including any provider-supplied attribution parameters.
                JoobleSearchAdapter.validateLink(hit.applyUrl());
                returned++;
                if (!seen.add(job.externalId())) continue;
                if (hit.originalSource() == null || hit.originalSource().isBlank()) missingSource++;
                if (hit.location() == null || hit.location().isBlank()) missingLocation++;
                if (job.cityCode() != null) mapped++;
            }
        }
        return new Summary(pages.size(), returned, seen.size(), returned - seen.size(),
                missingSource, missingLocation, mapped, empty);
    }

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("INVALID_PILOT_RESULT");
    }
}
