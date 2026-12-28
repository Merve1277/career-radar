package com.careerradar.ingestion.jobicy;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import com.careerradar.catalog.JobicyCatalog;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
@Profile("local-live")
class LocalJobicyImport implements ApplicationRunner {
    record Capture(Instant checkedAt, List<JobicyAdapter.Entry> entries) {}
    private final JobicyCatalog catalog;

    LocalJobicyImport(JobicyCatalog catalog) { this.catalog = catalog; }

    public void run(ApplicationArguments args) {
        if (!args.containsOption("jobicy-file")) return;
        var path = Path.of(args.getOptionValues("jobicy-file").get(0));
        var capture = JsonMapper.builder().build().readValue(path.toFile(), Capture.class);
        catalog.ingest(capture.entries().stream().map(e -> {
            if (!"JOBICY".equals(e.hit().sourceCode())) throw new IllegalArgumentException("INVALID_SOURCE");
            return new JobicyCatalog.Record(e.hit().job(), e.hit().applyUrl(), e.hit().location(),
                    e.description(), String.join(",", e.levels()), String.join(",", e.types()),
                    JobicyAdapter.classify(e.hit().location(), e.description()).name(), e.availability().name());
        }).toList(), capture.checkedAt());
    }
}
