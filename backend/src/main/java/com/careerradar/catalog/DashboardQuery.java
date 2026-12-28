package com.careerradar.catalog;

import java.util.List;
import java.util.UUID;

import com.careerradar.catalog.DashboardController.Overview;
import com.careerradar.catalog.DashboardController.RecentJob;
import com.careerradar.catalog.DashboardController.Source;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
class DashboardQuery {
    private final LocalCatalog catalog;
    private final SourceRegistry registry;
    private final NamedParameterJdbcTemplate jdbc;

    DashboardQuery(LocalCatalog catalog, SourceRegistry registry, NamedParameterJdbcTemplate jdbc) {
        this.catalog = catalog;
        this.registry = registry;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Overview read() {
        var sources = registry.findAll().stream()
                .filter(s -> List.of("DEMO_JSON", "DEMO_FEED", "JOOBLE_TR").contains(s.code()) || (catalog.enabled && s.code().equals("JOBICY")))
                .map(s -> new Source(s.code(), s.name(), s.demo(),
                        catalog.permits(s),
                        s.status(), s.lastSuccessAt())).toList();
        var allowed = sources.stream().filter(Source::available).map(Source::code).toList();
        if (allowed.isEmpty()) return new Overview(0, 0, 0, List.of(), sources, catalog.enabled, 0, 0);

        // Select the freshest permitted listing before counting or limiting unique jobs.
        var rows = jdbc.query(VisibleJobs.SQL + """
                SELECT v.*, totals.* FROM visible v CROSS JOIN (
                    SELECT count(*) AS total, count(*) FILTER (WHERE NOT is_demo) AS real_count, count(*) FILTER (WHERE level = 'INTERN') AS interns,
                           count(DISTINCT city_code) AS cities FROM visible
                ) totals ORDER BY is_demo,  first_published_at DESC, id DESC LIMIT 5
                """, new MapSqlParameterSource("allowed", allowed), (r, i) -> new Row(
                r.getLong("real_count"), r.getLong("total"), r.getLong("interns"), r.getLong("cities"),
                new RecentJob(r.getObject("id", UUID.class), r.getString("title"), r.getString("company"),
                        r.getString("city_code"), r.getObject("level") == null ? null : JobLevel.valueOf(r.getString("level")),
                        r.getObject("work_mode") == null ? null : WorkMode.valueOf(r.getString("work_mode")),
                        r.getTimestamp("first_published_at").toInstant(), r.getTimestamp(r.getBoolean("is_demo") ? "last_seen_at" : "verified_at").toInstant(),
                        r.getString("code"), r.getBoolean("is_demo"))));
        if (rows.isEmpty()) return new Overview(0, 0, 0, List.of(), sources, catalog.enabled, 0, 0);
        var totals = rows.get(0);
        return new Overview(totals.total(), totals.interns(), totals.cities(),
                rows.stream().map(Row::job).toList(), sources, catalog.enabled, totals.real(), totals.total()-totals.real());
    }

    private record Row(long real, long total, long interns, long cities, RecentJob job) {}
}
