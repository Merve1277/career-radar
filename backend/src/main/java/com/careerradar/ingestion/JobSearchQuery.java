package com.careerradar.ingestion;

/** Provider-neutral search query. Pages are one-based. */
public record JobSearchQuery(String keywords, String location, int page, int size) {
    public JobSearchQuery {
        keywords = validate(keywords);
        location = validate(location);
        if (page < 1 || page > 1000 || size < 1 || size > 50) {
            throw new IllegalArgumentException("INVALID_QUERY");
        }
    }

    private static String validate(String value) {
        if (value == null || value.isBlank() || value.length() > 100
                || value.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("INVALID_QUERY");
        }
        return value.strip();
    }

    @Override
    public String toString() {
        return "JobSearchQuery[redacted]";
    }
}
