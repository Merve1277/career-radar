package com.careerradar.catalog;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

@Component
public class JobNormalizer {
    private static final Locale TURKISH = Locale.forLanguageTag("tr");
    private static final Pattern SPACE = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);
    private static final Pattern CITY = Pattern.compile("0[1-9]|[1-7][0-9]|8[01]");
    private static final Set<String> TRACKING_PARAMETERS = Set.of(
            "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content", "gclid", "fbclid");

    /** Normalizes transient search results without introducing a catalog deduplication URL. */
    public NormalizedJob normalizeSearchResult(IncomingJob raw) {
        if (raw == null || raw.deduplicationUrl() != null) {
            throw new IllegalArgumentException("INVALID_SEARCH_RECORD");
        }
        return normalize(raw);
    }

    NormalizedJob normalize(IncomingJob raw) {
        if (raw == null) {
            throw new IllegalArgumentException("INVALID_RECORD");
        }
        String externalId = identifier(raw.externalId());
        String title = text(raw.title(), 300);
        String company = text(raw.company(), 200);
        String cityCode = raw.cityCode();
        if (cityCode != null && !validCity(cityCode)) {
            throw new IllegalArgumentException("INVALID_CITY");
        }
        if (raw.postedAt() != null && raw.expiresAt() != null
                && raw.expiresAt().isBefore(raw.postedAt())) {
            throw new IllegalArgumentException("INVALID_DATES");
        }
        String normalizedCompany = fold(company);
        String url = canonicalDemoUrl(raw.deduplicationUrl());
        String dedupKey = url == null ? null : digest(normalizedCompany + "\n" + url);
        List<String> skills = raw.skills() == null ? List.of() : raw.skills().stream()
                .map(this::normalizeSkill)
                .distinct().sorted().toList();
        if (skills.size() > 30) {
            throw new IllegalArgumentException("TOO_MANY_SKILLS");
        }
        return new NormalizedJob(externalId, title, company, fold(title), normalizedCompany,
                cityCode, raw.level(), raw.workMode(), skills, dedupKey, raw.postedAt(), raw.expiresAt(), raw.employmentType());
    }

    private String identifier(String value) {
        if (value == null || value.isBlank() || value.length() > 200
                || !value.equals(value.strip()) || value.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("INVALID_ID");
        }
        return value;
    }

    public boolean validCity(String code) { return CITY.matcher(code).matches(); }

    public String normalizeSkill(String skill) { return text(skill, 80).toLowerCase(Locale.ROOT); }

    public String text(String value, int limit) {
        if (value == null) {
            throw new IllegalArgumentException("MISSING_TEXT");
        }
        String normalized = SPACE.matcher(Normalizer.normalize(value, Normalizer.Form.NFKC))
                .replaceAll(" ").strip();
        if (normalized.isEmpty() || normalized.length() > limit || normalized.contains("<")
                || normalized.contains(">") || normalized.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("INVALID_TEXT");
        }
        return normalized;
    }

    public String fold(String value) {
        return Normalizer.normalize(value.toLowerCase(TURKISH), Normalizer.Form.NFC);
    }

    // Only fictional .invalid posting URLs are accepted in M2.1. Uncertain URLs do not deduplicate.
    private String canonicalDemoUrl(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        if (value.length() > 2048) {
            throw new IllegalArgumentException("INVALID_URL");
        }
        URI uri = URI.create(value);
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                || !uri.getHost().toLowerCase(Locale.ROOT).endsWith(".invalid")
                || uri.getRawUserInfo() != null || uri.getPort() != -1) {
            throw new IllegalArgumentException("INVALID_DEMO_URL");
        }
        if (uri.getRawFragment() != null || !uri.getRawPath().matches("/jobs/[A-Za-z0-9_-]+")) {
            return null;
        }
        String query = uri.getRawQuery();
        if (query != null) {
            query = String.join("&", Arrays.stream(query.split("&", -1))
                    .filter(parameter -> !TRACKING_PARAMETERS.contains(parameter.split("=", 2)[0]))
                    .toList());
        }
        return "https://" + uri.getHost().toLowerCase(Locale.ROOT) + uri.getRawPath()
                + (query == null || query.isEmpty() ? "" : "?" + query);
    }

    private String digest(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 unavailable", impossible);
        }
    }
}
