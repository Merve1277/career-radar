package com.careerradar.ingestion.jooble;

import java.net.URI;
import java.text.Normalizer;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import java.util.regex.Pattern;

import com.careerradar.catalog.IncomingJob;
import com.careerradar.catalog.JobNormalizer;
import com.careerradar.catalog.JobSource;
import com.careerradar.catalog.SourceKind;
import com.careerradar.catalog.SourceRegistry;
import com.careerradar.catalog.SourceStatus;
import com.careerradar.ingestion.JobSearchAdapter;
import com.careerradar.ingestion.JobSearchHit;
import com.careerradar.ingestion.JobSearchQuery;
import com.careerradar.ingestion.JobSearchResult;

public final class JoobleSearchAdapter implements JobSearchAdapter {
    private static final String SOURCE_CODE = "JOOBLE_TR";
    private static final Pattern SPACE = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);
    private static final Map<String, String> KNOWN_CITIES = Map.of(
            "ankara", "06", "istanbul", "34", "izmir", "35");

    private final SourceRegistry registry;
    private final JobNormalizer normalizer;
    private final JoobleHttpClient client;
    private final JoobleQuota quota;
    private final Supplier<String> credentials;
    private final Clock clock;

    JoobleSearchAdapter(SourceRegistry registry, JobNormalizer normalizer, JoobleHttpClient client,
                        JoobleQuota quota, Supplier<String> credentials, Clock clock) {
        this.registry = registry;
        this.normalizer = normalizer;
        this.client = client;
        this.quota = quota;
        this.credentials = credentials;
        this.clock = clock;
    }

    @Override
    public String sourceCode() {
        return SOURCE_CODE;
    }

    @Override
    public JobSearchResult search(JobSearchQuery query) {
        if (query == null) {
            throw new JoobleException(JoobleError.INVALID_QUERY);
        }
        JobSource source;
        try {
            source = registry.findByCode(SOURCE_CODE)
                    .filter(this::permitted)
                    .orElseThrow(() -> new JoobleException(JoobleError.SOURCE_NOT_ALLOWED));
        } catch (org.springframework.dao.DataAccessException unavailable) {
            throw new JoobleException(JoobleError.STORAGE_UNAVAILABLE);
        }
        String key;
        try {
            key = credentials.get();
        } catch (RuntimeException unavailable) {
            throw new JoobleException(JoobleError.CREDENTIALS_MISSING);
        }
        JoobleHttpClient.validateCredential(key);
        if (query.keywords().contains(key) || query.location().contains(key)) {
            throw new JoobleException(JoobleError.INVALID_QUERY);
        }
        quota.reserve(source.id(), clock.instant());
        try {
            JoobleResponse response = client.search(JoobleRequest.from(query), key);
            return normalize(response, query);
        } catch (JoobleException failure) {
            if (failure.code() == JoobleError.RATE_LIMITED) {
                quota.rateLimited(source.id(), failure.retryAt());
            } else if (failure.code() == JoobleError.ACCESS_DENIED) {
                quota.accessDenied(source.id());
            }
            throw failure;
        }
    }

    private boolean permitted(JobSource source) {
        return source.kind() == SourceKind.JOB_API && !source.demo() && source.enabled()
                && source.status() == SourceStatus.VERIFIED
                && source.permissionRef() != null && !source.permissionRef().isBlank()
                && source.reviewAt() != null
                && !source.reviewAt().isBefore(clock.instant().atOffset(ZoneOffset.UTC).toLocalDate());
    }

    private JobSearchResult normalize(JoobleResponse response, JobSearchQuery query) {
        if (response.totalCount() == null || response.totalCount() < 0 || response.jobs() == null
                || response.jobs().size() > query.size() || response.totalCount() < response.jobs().size()) {
            throw new JoobleException(JoobleError.INVALID_RESPONSE);
        }
        var ids = new HashSet<Long>();
        var hits = new ArrayList<JobSearchHit>();
        try {
            for (JoobleJobDto raw : response.jobs()) {
                if (raw == null || raw.id() == null || raw.id() <= 0 || !ids.add(raw.id())) {
                    throw new JoobleException(JoobleError.INVALID_RESPONSE);
                }
                String location = optionalText(raw.location(), 300);
                String cityCode = location == null ? null : KNOWN_CITIES.get(
                        location.toLowerCase(Locale.ROOT).replace("i\u0307", "i").replace('ı', 'i'));
                var normalized = normalizer.normalizeSearchResult(new IncomingJob(
                        raw.id().toString(), raw.title(), raw.company(), cityCode, null, null,
                        List.of(), null, null, null));
                hits.add(new JobSearchHit(normalized, location, validateLink(raw.link()),
                        SOURCE_CODE, optionalText(raw.source(), 300)));
            }
        } catch (IllegalArgumentException invalid) {
            throw new JoobleException(JoobleError.INVALID_RESPONSE);
        }
        return new JobSearchResult(response.totalCount(), query.page(), query.size(), hits);
    }

    private String optionalText(String value, int maxLength) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String clean = SPACE.matcher(Normalizer.normalize(value, Normalizer.Form.NFKC)).replaceAll(" ").strip();
        if (clean.length() > maxLength || clean.contains("<") || clean.contains(">")
                || clean.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("INVALID_TEXT");
        }
        return clean;
    }

    private String validateLink(String value) {
        if (value == null || value.length() > 2048) {
            throw new IllegalArgumentException("INVALID_LINK");
        }
        URI uri = URI.create(value);
        if (!"https".equalsIgnoreCase(uri.getScheme()) || !"tr.jooble.org".equalsIgnoreCase(uri.getHost())
                || uri.getRawUserInfo() != null || uri.getPort() != -1 || uri.getRawPath() == null
                || !uri.getRawPath().matches("/jdp/[A-Za-z0-9_-]+/?")) {
            throw new IllegalArgumentException("INVALID_LINK");
        }
        return value;
    }
}
