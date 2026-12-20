package com.careerradar.catalog;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Properties;
import java.util.Set;

import org.springframework.core.io.ClassPathResource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class SourceDirectoryController {
    private static final Set<SourceKind> INSTITUTIONS = Set.of(SourceKind.BANK, SourceKind.DEFENSE,
            SourceKind.TECHNOLOGY, SourceKind.TECHNOPARK, SourceKind.PUBLIC);
    private final SourceRegistry registry;
    private final Properties approved = new Properties();

    SourceDirectoryController(SourceRegistry registry) throws IOException {
        this.registry = registry;
        try (var input = new ClassPathResource("directory-links.properties").getInputStream()) {
            approved.load(input);
        }
    }

    record Entry(String code, String name, SourceKind category, SourceStatus status,
                 String officialUrl, LocalDate researchedAt) {}

    @GetMapping("/api/v1/source-directory")
    ResponseEntity<List<Entry>> directory() {
        var entries = registry.findAll().stream()
                .filter(s -> !s.demo() && INSTITUTIONS.contains(s.kind()))
                .map(s -> new Entry(s.code(), s.name(), s.kind(), s.status(), reviewedLink(s), s.researchedAt()))
                .toList();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(entries);
    }

    private String reviewedLink(JobSource source) {
        String url = source.officialUrl();
        return source.status() != SourceStatus.UNVERIFIED && url != null && url.startsWith("https://")
                && url.equals(approved.getProperty(source.code())) ? url : null;
    }

    @ExceptionHandler({org.springframework.dao.DataAccessException.class,
            org.springframework.transaction.TransactionException.class})
    ProblemDetail unavailable() {
        var problem = ProblemDetail.forStatus(HttpStatus.SERVICE_UNAVAILABLE);
        problem.setProperty("code", "DIRECTORY_UNAVAILABLE");
        return problem;
    }
}
