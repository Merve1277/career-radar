package com.careerradar.catalog;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
class DashboardController {
    private final DashboardQuery query;

    DashboardController(DashboardQuery query) {
        this.query = query;
    }

    @GetMapping("/dashboard")
    String page() {
        return "forward:/index.html";
    }

    @GetMapping("/api/v1/dashboard")
    ResponseEntity<Overview> overview() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(query.read());
    }

    @ExceptionHandler({org.springframework.dao.DataAccessException.class,
            org.springframework.transaction.TransactionException.class})
    ProblemDetail unavailable() {
        var problem = ProblemDetail.forStatus(HttpStatus.SERVICE_UNAVAILABLE);
        problem.setProperty("code", "DASHBOARD_UNAVAILABLE");
        return problem;
    }

    record Overview(long openJobs, long internships, long cities, List<RecentJob> recentJobs,
                    List<Source> sources, boolean liveEnabled, long realJobs, long demoJobs) {}
    record RecentJob(UUID id, String title, String company, String cityCode, JobLevel level,
                     WorkMode workMode, Instant firstPublishedAt, Instant lastSeenAt,
                     String sourceCode, boolean isDemo) {}
    record Source(String code, String name, boolean isDemo, boolean available,
                  SourceStatus status, Instant lastSuccessAt) {}
}
