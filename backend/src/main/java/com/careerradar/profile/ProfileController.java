package com.careerradar.profile;

import java.util.UUID;

import com.careerradar.catalog.JobNormalizer;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@RestController
@RequestMapping("/api/v1/me/profile")
class ProfileController {
    private final JdbcTemplate jdbc;
    private final JobNormalizer normalizer;
    private final JsonMapper json;

    ProfileController(JdbcTemplate jdbc, JobNormalizer normalizer, JsonMapper json) {
        this.jdbc = jdbc;
        this.normalizer = normalizer;
        this.json = json;
    }

    @GetMapping
    CareerProfile get(@AuthenticationPrincipal UUID account) {
        return jdbc.query("SELECT profile FROM career_profiles WHERE account_id = ?",
                (row, i) -> json.readValue(row.getString(1), CareerProfile.class), account)
                .stream().findFirst().orElseGet(() -> CareerProfile.parse(json.createObjectNode(), normalizer));
    }

    @PutMapping
    @Transactional
    public CareerProfile replace(@AuthenticationPrincipal UUID account, @RequestBody JsonNode body) {
        CareerProfile profile;
        try {
            profile = CareerProfile.parse(body, normalizer);
        } catch (IllegalArgumentException invalid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid profile");
        }
        jdbc.update("""
                INSERT INTO career_profiles (account_id, profile) VALUES (?, ?::jsonb)
                ON CONFLICT (account_id) DO UPDATE SET profile = EXCLUDED.profile, updated_at = CURRENT_TIMESTAMP
                """, account, json.writeValueAsString(profile));
        return profile;
    }
}
