package com.careerradar.tracking;

import com.careerradar.matching.Opportunity;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class PersonalCandidates {
    private final JdbcTemplate jdbc;
    PersonalCandidates(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<Opportunity> planned(UUID owner) {
        return jdbc.query("""
            SELECT * FROM applications WHERE account_id=? AND job_id IS NULL AND status='PLANNED'
            AND (deadline IS NULL OR deadline > (now() AT TIME ZONE 'Europe/Istanbul')::date OR
                (deadline=(now() AT TIME ZONE 'Europe/Istanbul')::date AND
                (deadline_time IS NULL OR deadline_time>(now() AT TIME ZONE 'Europe/Istanbul')::time)))
            ORDER BY deadline NULLS LAST, id
            """, (r,i) -> {
                var data = Recruitment.from(r);
                return new Opportunity(r.getObject("id",UUID.class),r.getBoolean("demo")?"DEMO":"MANUAL",
                    r.getString("position_title"),r.getString("company"),r.getString("city"),null,null,
                    data.employmentType(),r.getString("category"),List.of(),data.requirements(),null,
                    new Opportunity.Rules(data.education(),data.degrees(),data.codes(),data.kpssType(),
                        data.kpssYear(),data.minimumScore(),data.requirements()!=null || data.documents()!=null));
            },owner);
    }
}
