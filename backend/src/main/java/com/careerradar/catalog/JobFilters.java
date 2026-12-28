package com.careerradar.catalog;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.util.MultiValueMap;

record JobFilters(String q, String cityCode, JobLevel level, EmploymentType employmentType,
                  WorkMode workMode, List<String> skills, Sort sort, int page, int size,
                  View view, Origin source, Eligibility eligibility) {
    enum View { REAL, DEMO }
    enum Origin { JOBICY, DEMO_FEED, DEMO_JSON }
    enum Eligibility { TURKIYE, WORLDWIDE, UNCONFIRMED }
    enum Sort {
        NEWEST("first_published_at DESC, id DESC"),
        OLDEST("first_published_at ASC, id ASC"),
        TITLE("normalized_title ASC, id DESC");

        final String order;

        Sort(String order) {
            this.order = order;
        }
    }

    private static final Set<String> KEYS = Set.of("q", "cityCode", "level", "employmentType",
            "workMode", "skill", "sort", "page", "size", "view", "source", "eligibility");

    static JobFilters parse(MultiValueMap<String, String> params) {
        params.forEach((key, values) -> {
            if (!KEYS.contains(key) || (!key.equals("skill") && values.size() != 1)
                    || values.size() > 30 || values.stream().anyMatch(v -> v == null
                    || v.codePoints().anyMatch(Character::isISOControl))) throw new IllegalArgumentException();
        });
        String q = params.getFirst("q");
        String city = params.getFirst("cityCode");
        int page = number(params.getFirst("page"), 0);
        int size = number(params.getFirst("size"), 20);
        if (page < 0 || size < 1 || size > 50 || (q != null && q.length() > 100)
                || (city != null && !city.matches("0[1-9]|[1-7][0-9]|8[01]"))) {
            throw new IllegalArgumentException();
        }
        var skills = params.getOrDefault("skill", List.of()).stream().map(value -> {
            if (value.isBlank() || value.length() > 80) throw new IllegalArgumentException();
            return value.strip().toLowerCase(Locale.ROOT);
        }).distinct().toList();
        String term = Normalizer.normalize(q == null ? "" : q.strip(), Normalizer.Form.NFKC)
                .toLowerCase(Locale.forLanguageTag("tr")).replace('ı', 'i');
        return new JobFilters(term, city, optional(JobLevel.class, params.getFirst("level")),
                optional(EmploymentType.class, params.getFirst("employmentType")),
                optional(WorkMode.class, params.getFirst("workMode")), skills,
                params.containsKey("sort") ? Sort.valueOf(params.getFirst("sort")) : Sort.NEWEST, page, size,
                optional(View.class, params.getFirst("view")), optional(Origin.class, params.getFirst("source")),
                optional(Eligibility.class, params.getFirst("eligibility")));
    }

    private static int number(String value, int fallback) {
        if (value == null) return fallback;
        if (!value.matches("[0-9]{1,10}")) throw new IllegalArgumentException();
        return Integer.parseInt(value);
    }

    private static <T extends Enum<T>> T optional(Class<T> type, String value) {
        return value == null ? null : Enum.valueOf(type, value);
    }
}
