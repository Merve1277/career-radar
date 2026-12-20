package com.careerradar.ingestion;

import java.time.Duration;

import com.careerradar.catalog.CatalogService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.context.ApplicationContext;
import org.springframework.test.annotation.DirtiesContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest(properties = {
        "spring.flyway.default-schema=scheduled_workflow",
        "spring.flyway.schemas=scheduled_workflow",
        "spring.datasource.hikari.connection-init-sql=SET search_path TO scheduled_workflow",
        "careerradar.ingestion.scheduler.enabled=true",
        "careerradar.ingestion.scheduler.poll-ms=100",
        "careerradar.ingestion.scheduler.initial-delay-ms=100",
        "careerradar.ingestion.daily-attempt-budget=1000",
        "careerradar.jooble.enabled=false"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ScheduledWorkflowIntegrationTest {
    @Autowired private JdbcTemplate jdbc;
    @Autowired private CatalogService catalog;
    @Autowired private ApplicationContext context;

    @Test
    void actualSpringSchedulerRunsEligibleSyntheticSourcesOnly() {
        assertThat(context.getBeansOfType(IngestionScheduler.class)).hasSize(1);
        long before = successes();
        jdbc.update("UPDATE ingestion_source_state SET next_run_at = NULL WHERE lease_token IS NULL");
        await().atMost(Duration.ofSeconds(8)).pollInterval(Duration.ofMillis(50))
                .untilAsserted(() -> {
                    assertThat(successes()).isGreaterThan(before);
                    assertThat(catalog.countJobs(true)).isEqualTo(17);
                });
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM ingestion_runs r JOIN sources s ON s.id = r.source_id WHERE NOT s.is_demo
                """, Integer.class)).isZero();
    }

    private long successes() {
        return jdbc.queryForObject("SELECT count(*) FROM ingestion_runs WHERE status = 'SUCCESS'", Long.class);
    }
}
