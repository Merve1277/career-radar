package com.careerradar.catalog;

import java.util.UUID;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
class JobSearchController {
    private final JobSearchQuery query;

    JobSearchController(JobSearchQuery query) {
        this.query = query;
    }

    @GetMapping({"/jobs", "/jobs/{id}", "/sources"})
    String page() {
        return "forward:/index.html";
    }

    @GetMapping("/api/v1/jobs/{id}")
    ResponseEntity<?> detail(@PathVariable String id) {
        UUID uuid;
        try {
            uuid = UUID.fromString(id);
        } catch (IllegalArgumentException invalid) {
            return missing();
        }
        if (!uuid.toString().equalsIgnoreCase(id)) return missing();
        var result = query.detail(uuid);
        if (result.isEmpty()) return missing();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(result.get());
    }

    private ResponseEntity<ProblemDetail> missing() {
        var problem = ProblemDetail.forStatus(HttpStatus.NOT_FOUND);
        problem.setProperty("code", "JOB_NOT_FOUND");
        return ResponseEntity.status(HttpStatus.NOT_FOUND).cacheControl(CacheControl.noStore()).body(problem);
    }

    @GetMapping("/api/v1/jobs")
    ResponseEntity<?> search(@RequestParam MultiValueMap<String, String> params) {
        JobFilters filters;
        try {
            filters = JobFilters.parse(params);
        } catch (IllegalArgumentException invalid) {
            var problem = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
            problem.setProperty("code", "INVALID_FILTER");
            return ResponseEntity.badRequest().body(problem);
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(query.search(filters));
    }

    @ExceptionHandler({org.springframework.dao.DataAccessException.class,
            org.springframework.transaction.TransactionException.class})
    ProblemDetail unavailable() {
        var problem = ProblemDetail.forStatus(HttpStatus.SERVICE_UNAVAILABLE);
        problem.setProperty("code", "SEARCH_UNAVAILABLE");
        return problem;
    }
}
