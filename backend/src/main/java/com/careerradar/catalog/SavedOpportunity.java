package com.careerradar.catalog;

import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class SavedOpportunity {
    private final NamedParameterJdbcTemplate jdbc;
    private final SourceRegistry sources;

    public SavedOpportunity(NamedParameterJdbcTemplate jdbc, SourceRegistry sources) {
        this.jdbc = jdbc;
        this.sources = sources;
    }

    public record Seed(UUID jobId, String company, String position, String cityCode) {}

    public Optional<Seed> find(UUID account, UUID job) {
        var allowed = sources.findAll().stream().filter(VisibleJobs::permits).map(JobSource::code).toList();
        if (allowed.isEmpty()) return Optional.empty();
        return jdbc.query(VisibleJobs.SQL + """
                SELECT v.company, v.title, v.city_code FROM visible v JOIN saved_jobs b ON b.job_id = v.id
                WHERE b.account_id = :owner AND b.job_id = :job FOR SHARE OF b
                """, new MapSqlParameterSource("owner", account).addValue("job", job).addValue("allowed", allowed),
                (row, i) -> new Seed(job, row.getString(1), row.getString(2).replaceFirst("^Demo — ", ""),
                        row.getString(3))).stream().findFirst();
    }
}
