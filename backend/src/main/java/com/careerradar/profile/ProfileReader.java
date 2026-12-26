package com.careerradar.profile;

import com.careerradar.catalog.JobNormalizer;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

@Service
public class ProfileReader {
    private final JdbcTemplate jdbc;
    private final JobNormalizer normalizer;
    private final JsonMapper json;

    ProfileReader(JdbcTemplate jdbc, JobNormalizer normalizer, JsonMapper json) {
        this.jdbc = jdbc;
        this.normalizer = normalizer;
        this.json = json;
    }

    public CareerProfile read(UUID owner) {
        return jdbc.query("SELECT profile FROM career_profiles WHERE account_id=?",
                (r,i) -> CareerProfile.parse(json.readTree(r.getString(1)),normalizer),owner)
                .stream().findFirst().orElseGet(() -> CareerProfile.parse(json.createObjectNode(),normalizer));
    }
}
