package com.careerradar.catalog;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
class JobSearchQuery {
    private final SourceRegistry registry;
    private final NamedParameterJdbcTemplate jdbc;

    JobSearchQuery(SourceRegistry registry, NamedParameterJdbcTemplate jdbc) {
        this.registry = registry;
        this.jdbc = jdbc;
    }

    record Item(UUID id, String title, String company, String cityCode, JobLevel level,
                EmploymentType employmentType, WorkMode workMode, List<String> skills,
                Instant firstPublishedAt, Instant lastSeenAt, String sourceCode, boolean isDemo) {}
    record Page(List<Item> items, int page, int size, long totalItems, long totalPages, boolean hasNext) {}

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Page search(JobFilters filters) {
        var allowed = registry.findAll().stream().filter(VisibleJobs::permits).map(JobSource::code).toList();
        if (allowed.isEmpty()) return new Page(List.of(), filters.page(), filters.size(), 0, 0, false);
        var params = new MapSqlParameterSource("allowed", allowed);
        var where = new StringBuilder(" FROM visible WHERE true");
        if (!filters.q().isEmpty()) {
            where.append("""
                     AND (strpos(translate(normalized_title, 'ı', 'i'), :q) > 0
                       OR strpos(translate(normalized_company, 'ı', 'i'), :q) > 0
                       OR :q = ANY(skills))
                    """);
            params.addValue("q", filters.q());
        }
        equal(where, params, "city_code", filters.cityCode());
        equal(where, params, "level", filters.level());
        equal(where, params, "work_mode", filters.workMode());
        equal(where, params, "employment_type", filters.employmentType());
        for (int i = 0; i < filters.skills().size(); i++) {
            where.append(" AND :skill").append(i).append(" = ANY(skills)");
            params.addValue("skill" + i, filters.skills().get(i));
        }

        long total = jdbc.queryForObject(VisibleJobs.SQL + "SELECT count(*)" + where, params, Long.class);
        long pages = (total + filters.size() - 1) / filters.size();
        if (filters.page() >= pages) return new Page(List.of(), filters.page(), filters.size(), total, pages, false);
        params.addValue("size", filters.size()).addValue("offset", (long) filters.page() * filters.size());
        // Only server-owned enum constants supply ORDER BY syntax.
        var items = jdbc.query(VisibleJobs.SQL + "SELECT *" + where + " ORDER BY " + filters.sort().order
                + " LIMIT :size OFFSET :offset", params, (r, i) -> new Item(
                r.getObject("id", UUID.class), r.getString("title"), r.getString("company"), r.getString("city_code"),
                value(JobLevel.class, r.getString("level")), value(EmploymentType.class, r.getString("employment_type")),
                value(WorkMode.class, r.getString("work_mode")), Arrays.asList((String[]) r.getArray("skills").getArray()),
                r.getTimestamp("first_published_at").toInstant(), r.getTimestamp("last_seen_at").toInstant(),
                r.getString("code"), true));
        return new Page(items, filters.page(), filters.size(), total, pages, filters.page() + 1L < pages);
    }

    private static void equal(StringBuilder sql, MapSqlParameterSource params, String column, Object value) {
        if (value == null) return;
        sql.append(" AND ").append(column).append(" = :").append(column);
        params.addValue(column, value.toString());
    }

    private static <T extends Enum<T>> T value(Class<T> type, String value) {
        return value == null ? null : Enum.valueOf(type, value);
    }
}
