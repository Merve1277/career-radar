package com.careerradar.ingestion;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.careerradar.catalog.EmploymentType;
import com.careerradar.catalog.IncomingJob;
import com.careerradar.catalog.JobLevel;
import com.careerradar.catalog.WorkMode;

final class SyntheticFixtures {
    private SyntheticFixtures() {
    }

    private record Role(String title, JobLevel level, WorkMode mode, EmploymentType employment) {}

    private static final List<Role> ROLES = List.of(
            new Role("Java Intern", JobLevel.INTERN, WorkMode.HYBRID, EmploymentType.INTERNSHIP),
            new Role("Frontend New Graduate", JobLevel.NEW_GRAD, WorkMode.REMOTE, EmploymentType.PART_TIME),
            new Role("Junior Test Engineer", JobLevel.JUNIOR, WorkMode.ONSITE, EmploymentType.FULL_TIME),
            new Role("Data Intern", JobLevel.INTERN, WorkMode.REMOTE, EmploymentType.INTERNSHIP),
            new Role("Junior Backend Engineer", JobLevel.JUNIOR, WorkMode.HYBRID, EmploymentType.FULL_TIME),
            new Role("Cloud Intern", JobLevel.INTERN, WorkMode.HYBRID, EmploymentType.INTERNSHIP),
            new Role("Graduate Developer", JobLevel.NEW_GRAD, WorkMode.ONSITE, EmploymentType.FULL_TIME),
            new Role("Junior Mobile Engineer", JobLevel.JUNIOR, WorkMode.REMOTE, EmploymentType.PART_TIME),
            new Role("Security Intern", JobLevel.INTERN, WorkMode.HYBRID, EmploymentType.INTERNSHIP),
            new Role("Junior QA Engineer", JobLevel.JUNIOR, WorkMode.ONSITE, EmploymentType.FULL_TIME));

    static List<IncomingJob> board(String prefix, int start) {
        List<IncomingJob> records = new ArrayList<>();
        String[] cities = {"06", "34", "35"};
        for (int i = start; i < start + 10; i++) {
            Role role = ROLES.get(i % ROLES.size());
            records.add(new IncomingJob(prefix + "-" + i, "Demo — " + role.title(),
                    "Demo Fictional Studio " + (i % 3 + 1), cities[i % cities.length],
                    role.level(), role.mode(),
                    List.of(i % 2 == 0 ? "java" : "typescript", "sql"),
                    "https://careerradar-demo.invalid/jobs/" + i + "?utm_source=" + prefix,
                    Instant.parse("2026-12-01T09:00:00Z"), null, role.employment()));
        }
        return List.copyOf(records);
    }
}
