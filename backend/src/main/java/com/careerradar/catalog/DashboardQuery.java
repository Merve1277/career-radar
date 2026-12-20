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
    private final SourceRegistry registry;
    private final NamedParameterJdbcTemplate jdbc;

    DashboardQuery(SourceRegistry registry, NamedParameterJdbcTemplate jdbc) {
        this.registry = registry;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Overview read() {
        var sources = registry.findAll().stream()
                .filter(s -> List.of("DEMO_JSON", "DEMO_FEED", "JOOBLE_TR").contains(s.code()))
                .map(s -> new Source(s.code(), s.name(), s.demo(),
                        s.demo() && !s.code().equals("JOOBLE_TR") && s.syntheticIngestionAllowed(),
                        s.status(), s.lastSuccessAt())).toList();
        var allowed = sources.stream().filter(Source::available).map(Source::code).toList();
        if (allowed.isEmpty()) return new Overview(0, 0, 0, List.of(), sources);

        // Select the freshest permitted listing before counting or limiting unique jobs.
        var rows = jdbc.query("""
                WITH visible AS (
                    SELECT DISTINCT ON (j.id) j.id, j.first_published_at, l.title, l.company,
                        l.city_code, l.level, l.work_mode, l.last_seen_at, s.code
                    FROM jobs j JOIN listings l ON l.job_id = j.id JOIN sources s ON s.id = l.source_id
                    WHERE j.is_demo AND j.closed_at IS NULL AND l.active AND s.code IN (:allowed)
                      AND (l.expires_at IS NULL OR l.expires_at > CURRENT_TIMESTAMP)
                    ORDER BY j.id, l.last_seen_at DESC, l.id DESC
                )
                SELECT v.*, totals.* FROM visible v CROSS JOIN (
                    SELECT count(*) AS total, count(*) FILTER (WHERE level = 'INTERN') AS interns,
                           count(DISTINCT city_code) AS cities FROM visible
                ) totals ORDER BY first_published_at DESC, id DESC LIMIT 5
                """, new MapSqlParameterSource("allowed", allowed), (r, i) -> new Row(
                r.getLong("total"), r.getLong("interns"), r.getLong("cities"),
                new RecentJob(r.getObject("id", UUID.class), r.getString("title"), r.getString("company"),
                        r.getString("city_code"), r.getObject("level") == null ? null : JobLevel.valueOf(r.getString("level")),
                        r.getObject("work_mode") == null ? null : WorkMode.valueOf(r.getString("work_mode")),
                        r.getTimestamp("first_published_at").toInstant(), r.getTimestamp("last_seen_at").toInstant(),
                        r.getString("code"), true)));
        if (rows.isEmpty()) return new Overview(0, 0, 0, List.of(), sources);
        var totals = rows.get(0);
        return new Overview(totals.total(), totals.interns(), totals.cities(),
                rows.stream().map(Row::job).toList(), sources);
    }

    private record Row(long total, long interns, long cities, RecentJob job) {}
}
