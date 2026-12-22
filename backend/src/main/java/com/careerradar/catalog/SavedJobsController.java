package com.careerradar.catalog;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/me/saved-jobs")
class SavedJobsController {
    private static final String JOIN = """
            FROM saved_jobs b JOIN visible v ON v.id = b.job_id
            WHERE b.account_id = :account
            """;
    private final NamedParameterJdbcTemplate jdbc;
    private final SourceRegistry registry;

    SavedJobsController(NamedParameterJdbcTemplate jdbc, SourceRegistry registry) {
        this.jdbc = jdbc;
        this.registry = registry;
    }

    record Entry(JobSearchQuery.Item job, Instant savedAt) {}
    record Page(List<Entry> items, int page, int size, long totalItems, long totalPages) {}
    enum Sort { NEWEST, OLDEST }

    private List<String> allowed() {
        return registry.findAll().stream().filter(VisibleJobs::permits).map(JobSource::code).toList();
    }

    @GetMapping
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Page list(@AuthenticationPrincipal UUID account, @RequestParam(defaultValue = "0") int page,
                     @RequestParam(defaultValue = "10") int size, @RequestParam(defaultValue = "NEWEST") Sort sort) {
        if (page < 0 || page > 100000 || size < 1 || size > 50) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        var sources = allowed();
        if (sources.isEmpty()) return new Page(List.of(), page, size, 0, 0);
        var params = new MapSqlParameterSource("account", account).addValue("allowed", sources)
                .addValue("limit", size).addValue("offset", (long) page * size);
        long total = jdbc.queryForObject(VisibleJobs.SQL + "SELECT count(*) " + JOIN, params, Long.class);
        String order = sort == Sort.NEWEST ? "b.saved_at DESC, b.job_id DESC" : "b.saved_at ASC, b.job_id ASC";
        var entries = jdbc.query(VisibleJobs.SQL + "SELECT v.*, b.saved_at " + JOIN
                        + " ORDER BY " + order + " LIMIT :limit OFFSET :offset", params,
                (row, i) -> new Entry(JobSearchQuery.item(row), row.getTimestamp("saved_at").toInstant()));
        return new Page(entries, page, size, total, (total + size - 1) / size);
    }

    @GetMapping("/status")
    List<UUID> status(@AuthenticationPrincipal UUID account, @RequestParam List<UUID> ids) {
        if (ids.isEmpty() || ids.size() > 50) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        var sources = allowed();
        if (sources.isEmpty()) return List.of();
        return jdbc.queryForList(VisibleJobs.SQL + "SELECT b.job_id " + JOIN + " AND b.job_id IN (:ids)",
                new MapSqlParameterSource("account", account).addValue("ids", ids)
                        .addValue("allowed", sources), UUID.class);
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void save(@AuthenticationPrincipal UUID account, @PathVariable UUID id) {
        var sources = allowed();
        if (sources.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        // Use a single snapshot to distinguish an invisible job from an existing bookmark.
        Boolean visible = jdbc.queryForObject(VisibleJobs.SQL + """
                , added AS (
                    INSERT INTO saved_jobs(account_id, job_id)
                    SELECT :account, id FROM visible WHERE id = :id
                    ON CONFLICT (account_id, job_id) DO NOTHING
                )
                SELECT EXISTS (SELECT 1 FROM visible WHERE id = :id)
                """, new MapSqlParameterSource("account", account).addValue("id", id)
                .addValue("allowed", sources), Boolean.class);
        if (!Boolean.TRUE.equals(visible)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@AuthenticationPrincipal UUID account, @PathVariable UUID id) {
        jdbc.update("DELETE FROM saved_jobs WHERE account_id = :account AND job_id = :id",
                new MapSqlParameterSource("account", account).addValue("id", id));
    }
}
