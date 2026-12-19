package com.careerradar.ingestion;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.careerradar.catalog.IncomingJob;
import com.careerradar.catalog.JobLevel;
import com.careerradar.catalog.WorkMode;

final class SyntheticFixtures {
    private SyntheticFixtures() {
    }

    static List<IncomingJob> board(String prefix, int start) {
        List<IncomingJob> records = new ArrayList<>();
        String[] roles = {"Java Intern", "Frontend New Graduate", "Junior Test Engineer",
                "Data Intern", "Junior Backend Engineer", "Cloud Intern", "Graduate Developer",
                "Junior Mobile Engineer", "Security Intern", "Junior QA Engineer"};
        String[] cities = {"06", "34", "35"};
        JobLevel[] levels = {JobLevel.INTERN, JobLevel.NEW_GRAD, JobLevel.JUNIOR};
        for (int i = start; i < start + 10; i++) {
            records.add(new IncomingJob(prefix + "-" + i, "Demo — " + roles[i % roles.length],
                    "Demo Fictional Studio " + (i % 3 + 1), cities[i % cities.length],
                    levels[i % levels.length], WorkMode.HYBRID,
                    List.of(i % 2 == 0 ? "java" : "typescript", "sql"),
                    "https://careerradar-demo.invalid/jobs/" + i + "?utm_source=" + prefix,
                    Instant.parse("2026-12-01T09:00:00Z"), null));
        }
        return List.copyOf(records);
    }
}
