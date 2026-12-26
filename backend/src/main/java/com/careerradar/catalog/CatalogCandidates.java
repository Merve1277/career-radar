package com.careerradar.catalog;

import com.careerradar.matching.Opportunity;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class CatalogCandidates {
    private final LocalCatalog catalog;
    private final NamedParameterJdbcTemplate jdbc;

    CatalogCandidates(LocalCatalog catalog, NamedParameterJdbcTemplate jdbc) {
        this.catalog = catalog;
        this.jdbc = jdbc;
    }

    public List<Opportunity> visible(UUID id) {
        var allowed = catalog.allowed();
        if (allowed.isEmpty()) return List.of();
        var params = new MapSqlParameterSource("allowed",allowed).addValue("id",id);
        return jdbc.query(VisibleJobs.SQL + """
             SELECT v.*,l.description FROM visible v JOIN listings l ON v.listing_id=l.id
             WHERE NOT v.is_demo AND NOT l.is_demo AND v.code='JOBICY'
             """ + (id == null ? "" : " AND v.id=:id") + " ORDER BY v.first_published_at DESC,v.id",
             params, (r,i) -> {
                var job = JobSearchQuery.item(r);
                return new Opportunity(job.id(),"JOBICY",job.title(),job.company(),job.cityCode(),
                    r.getString("work_mode"),job.sourceLevels()==null ? r.getString("level") : job.sourceLevels(),
                    job.employmentType()==null ? job.sourceTypes() : job.employmentType().name(),null,job.skills(),
                    r.getString("description"),job.eligibility(),null);
             });
    }
}
