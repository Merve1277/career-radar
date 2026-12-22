package com.careerradar.catalog;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;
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
    private final LocalCatalog registry;
    private final NamedParameterJdbcTemplate jdbc;

    JobSearchQuery(LocalCatalog registry, NamedParameterJdbcTemplate jdbc) {
        this.registry = registry;
        this.jdbc = jdbc;
    }

    record Item(UUID id, String title, String company, String cityCode, JobLevel level,
                EmploymentType employmentType, WorkMode workMode, List<String> skills,
                Instant firstPublishedAt, Instant lastSeenAt, String sourceCode, boolean isDemo,
                @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL) String applyUrl, String region, String eligibility, String sourceLevels, String sourceTypes, Instant verifiedAt) {}
    record Page(List<Item> items, int page, int size, long totalItems, long totalPages, boolean hasNext, boolean liveEnabled) {}

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Page search(JobFilters filters) {
        var allowed = registry.allowed();
        if (allowed.isEmpty()) return new Page(List.of(), filters.page(), filters.size(), 0, 0, false, registry.enabled);
        var params = new MapSqlParameterSource("allowed", allowed);
        var where = new StringBuilder(" FROM visible WHERE is_demo = :demo");
        params.addValue("demo", filters.view() == null ? !registry.enabled : filters.view() == JobFilters.View.DEMO);
        equal(where, params, "code", filters.source());
        equal(where, params, "eligibility", filters.eligibility());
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

        params.addValue("size", filters.size()).addValue("offset", (long) filters.page() * filters.size());
        // Count the same deduplicated rows without repeating the visibility sort.
        record Hit(Item item, long total) {}
        var hits = jdbc.query(VisibleJobs.SQL + "SELECT *, count(*) OVER () AS total" + where
                + " ORDER BY " + filters.sort().order + " LIMIT :size OFFSET :offset",
                params, (r, i) -> new Hit(item(r), r.getLong("total")));
        long total = hits.isEmpty() ? 0 : hits.get(0).total();
        if (hits.isEmpty() && filters.page() > 0) {
            // An out-of-range page has no row to carry the window count.
            total = jdbc.queryForObject(VisibleJobs.SQL + "SELECT count(*)" + where, params, Long.class);
        }
        long pages = (total + filters.size() - 1) / filters.size();
        var items = hits.stream().map(Hit::item).toList();
        return new Page(items, filters.page(), filters.size(), total, pages, filters.page() + 1L < pages, registry.enabled);
    }

    record Detail(Item job, String description, String requirements, List<Attribution> sources) {}
    record Attribution(String code, String name, Instant lastSeenAt) {}

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Optional<Detail> detail(UUID id) {
        var allowed = registry.allowed();
        if (allowed.isEmpty()) return Optional.empty();
        var params = new MapSqlParameterSource("allowed", allowed).addValue("id", id);
        var sources = jdbc.query("""
                SELECT s.code, s.name, l.last_seen_at FROM listings l JOIN sources s ON s.id = l.source_id
                WHERE l.job_id = :id AND l.active AND s.code IN (:allowed)
                  AND (l.expires_at IS NULL OR l.expires_at > CURRENT_TIMESTAMP)
                ORDER BY l.last_seen_at DESC, l.id DESC
                """, params, (r, i) -> new Attribution(r.getString("code"), r.getString("name"),
                r.getTimestamp("last_seen_at").toInstant()));
        return jdbc.query(VisibleJobs.SQL + """
                SELECT v.*, l.description, l.requirements FROM visible v
                JOIN listings l ON l.id = v.listing_id WHERE v.id = :id
                """, params, (r, i) -> new Detail(item(r), r.getString("description"),
                r.getString("requirements"), sources)).stream().findFirst();
    }

    static Item item(ResultSet r) throws SQLException {
        return new Item(
                r.getObject("id", UUID.class), r.getString("title"), r.getString("company"), r.getString("city_code"),
                value(JobLevel.class, r.getString("level")), value(EmploymentType.class, r.getString("employment_type")),
                value(WorkMode.class, r.getString("work_mode")), Arrays.asList((String[]) r.getArray("skills").getArray()),
                r.getTimestamp("first_published_at").toInstant(), r.getTimestamp("last_seen_at").toInstant(),
                r.getString("code"), r.getBoolean("is_demo"), r.getString("apply_url"),
                r.getString("region"), r.getString("eligibility"), r.getString("source_levels"),
                r.getString("source_types"), r.getTimestamp("verified_at") == null ? null : r.getTimestamp("verified_at").toInstant());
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
