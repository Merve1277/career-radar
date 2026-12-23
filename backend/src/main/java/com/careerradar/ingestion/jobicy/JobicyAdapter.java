package com.careerradar.ingestion.jobicy;

import com.careerradar.catalog.*;
import com.careerradar.ingestion.*;
import java.net.URI;
import java.time.Instant;
import java.util.*;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;

/** Deliberately not a Spring bean. Search pages are never closure snapshots. */
public final class JobicyAdapter implements JobSearchAdapter {
    private static final String API = "https://jobicy.com/api/jobs";
    static final String TECHNOLOGY = "engineering,data-science,cybersecurity";
    private final RestClient client;
    private final JobNormalizer normalizer;
    private boolean stopped;
    private final PilotBudget budget;
    private boolean validated;

    record Region(String geoName, String geoSlug) {}
    record Locations(List<Region> locations) {}
    record Listing(long id, String url, String jobTitle, String companyName, String jobGeo,
                   List<String> jobLevelSlugs, List<String> jobTypeSlugs, String jobDescription,
                   Instant pubDate, Instant expiryDate) {}
    record Feed(boolean success, int jobCount, List<Listing> jobs, String nextCursor, Boolean hasMore) {}
    record State(long id, String status) {}
    record States(boolean success, List<State> jobs) {}
    enum Availability { ACTIVE, CLOSED, UNKNOWN }
    enum Eligibility { TURKIYE, WORLDWIDE, UNCONFIRMED }
    record Entry(JobSearchHit hit, String description, List<String> levels, List<String> types,
                 Eligibility eligibility, Availability availability) {
        Entry withStatus(Availability status) {
            return new Entry(hit, description, levels, types, eligibility, status);
        }
    }
    record Batch(int retrieved, int invalid, List<Entry> entries, String nextCursor) {}

    JobicyAdapter(RestClient client, JobNormalizer normalizer) {
        this(client, normalizer, new PilotBudget(System::nanoTime));
    }

    JobicyAdapter(RestClient client, JobNormalizer normalizer, PilotBudget budget) {
        this.budget = budget;
        this.client = client;
        this.normalizer = normalizer;
    }

    public String sourceCode() { return "JOBICY"; }

    private synchronized <T> T read(String suffix, Class<T> type, int count) {
        if (stopped) throw new IllegalStateException("PILOT_STOPPED");
        budget.reserve(count);
        return Objects.requireNonNull(client.get().uri(URI.create(API + suffix)).retrieve()
                .onStatus(code -> code.value() == 429, (request, response) -> {
                    stopped = true;
                    throw new IllegalStateException("RATE_LIMITED Retry-After "
                            + response.getHeaders().getFirst(HttpHeaders.RETRY_AFTER));
                }).body(type));
    }

    void reuseValidatedTurkey() {
        validated = true;
    }

    void validateLocations() {
        validated = read("?get=locations", Locations.class, 0).locations().contains(new Region("Türkiye", "turkiye"));
        if (!validated) throw new IllegalStateException("UNKNOWN_LOCATION");
    }

    public JobSearchResult search(JobSearchQuery query) {
        if (query.page() != 1 || !query.location().equals("turkiye")
                || !Set.of("technology", "junior").contains(query.keywords()))
            throw new IllegalArgumentException("UNSUPPORTED_PILOT_QUERY");
        var batch = fetch(query.keywords().equals("junior"), query.size());
        var hits = batch.entries().stream().filter(e -> e.eligibility() != Eligibility.UNCONFIRMED)
                .map(Entry::hit).distinct().toList();
        return new JobSearchResult(hits.size(), 1, query.size(), hits);
    }

    Batch fetch(boolean junior, int count) {
        return fetch(junior, count, null);
    }

    Batch fetch(boolean junior, int count, String cursor) {
        String continuation = cursor == null ? "" : "&cursor=" +
                java.net.URLEncoder.encode(cursor, java.nio.charset.StandardCharsets.UTF_8).replace("+", "%20");
        if (!validated || count < 1 || count > 20) throw new IllegalArgumentException("INVALID_REQUEST");
        var feed = read("?count=" + count + "&geo=turkiye" + (junior ? "&level=entry-level,junior" : "")
                + "&industry=" + TECHNOLOGY + continuation, Feed.class, count);
        if (!feed.success() || feed.jobs().size() != feed.jobCount() || feed.jobCount() > count)
            throw new IllegalStateException("INVALID_FEED");
        String next = feed.nextCursor();
        if ((feed.hasMore() != null && feed.hasMore() != (next != null))
                || (next != null && (next.isBlank() || next.length() > 4096
                || next.chars().anyMatch(Character::isISOControl) || next.equals(cursor))))
            throw new IllegalStateException("INVALID_CONTINUATION");
        var entries = new ArrayList<Entry>();
        int invalid = 0;
        for (Listing row : feed.jobs()) {
            try {
                entries.add(convert(row));
            } catch (IllegalArgumentException ex) {
                invalid++;
            }
        }
        return new Batch(feed.jobCount(), invalid, List.copyOf(entries), next);
    }

    private Entry convert(Listing row) {
        if (row == null || row.id() <= 0 || row.url() == null || row.pubDate() == null
                || row.jobLevelSlugs() == null || row.jobTypeSlugs() == null
                || !row.url().startsWith("https://jobicy.com/jobs/" + row.id() + "-")
                || !row.url().matches("https://jobicy[.]com/jobs/[0-9]+-[a-zA-Z0-9_-]+"))
            throw new IllegalArgumentException("INVALID_LISTING");
        var levels = row.jobLevelSlugs();
        var types = row.jobTypeSlugs();
        EmploymentType type = types.size() != 1 ? null : switch (types.get(0)) {
            case "full-time" -> EmploymentType.FULL_TIME;
            case "part-time" -> EmploymentType.PART_TIME;
            case "internship" -> EmploymentType.INTERNSHIP;
            default -> null;
        };
        // Entry-level does not establish graduation. Keep all slugs alongside catalog values.
        JobLevel level = type == EmploymentType.INTERNSHIP ? JobLevel.INTERN
                : levels.contains("junior") ? JobLevel.JUNIOR : null;
        var job = normalizer.normalizeSearchResult(new IncomingJob(Long.toString(row.id()),
                row.jobTitle(), row.companyName(), null, level, WorkMode.REMOTE,
                List.of(), null, row.pubDate(), row.expiryDate(), type));
        String geo = normalizer.text(row.jobGeo(), 500);
        String description = PlainText.extract(row.jobDescription());
        if (description.isBlank()) throw new IllegalArgumentException("EMPTY_DESCRIPTION");
        Eligibility eligibility = classify(geo, description);
        return new Entry(new JobSearchHit(job, geo, row.url(), sourceCode(), "Jobicy"),
                description, List.copyOf(levels), List.copyOf(types), eligibility, Availability.UNKNOWN);
    }

    static Eligibility classify(String geo, String description) {
        var regions = Arrays.asList(geo.toLowerCase(Locale.ROOT).split("\\s*,\\s*"));
        if (description.matches("(?isu).*(based in|located in|reside in|must live|remote only in|location:|work authori[sz]ation|"
                + "restricted to|must be in|only candidates|eligible countries|only open to|excluding|except |"
                + "(us|usa|uk|eu|europe|canada|emea|india)[ -]only|not available in).*"))
            return Eligibility.UNCONFIRMED;
        if (regions.contains("türkiye") || regions.contains("turkey")) return Eligibility.TURKIYE;
        return regions.equals(List.of("anywhere")) ? Eligibility.WORLDWIDE : Eligibility.UNCONFIRMED;
    }

    Map<Long, Availability> statuses(Collection<Long> ids) {
        if (ids.isEmpty() || ids.size() > 100 || ids.stream().anyMatch(id -> id <= 0))
            throw new IllegalArgumentException("INVALID_IDS");
        var response = read("/status?ids=" + String.join(",", ids.stream().map(String::valueOf).toList()), States.class, 0);
        if (!response.success()) throw new IllegalStateException("INVALID_STATUS_RESPONSE");
        Map<Long, Availability> result = new HashMap<>();
        for (State state : response.jobs()) {
            var value = switch (Objects.toString(state.status(), "")) {
                case "active" -> Availability.ACTIVE;
                case "closed" -> Availability.CLOSED;
                default -> Availability.UNKNOWN;
            };
            if (!ids.contains(state.id()) || result.putIfAbsent(state.id(), value) != null)
                throw new IllegalStateException("INVALID_STATUS_ID");
        }
        return result;
    }
}
