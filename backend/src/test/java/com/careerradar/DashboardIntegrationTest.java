package com.careerradar;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import com.careerradar.ingestion.IngestionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.flyway.default-schema=dashboard_integration",
        "spring.flyway.schemas=dashboard_integration",
        "spring.datasource.hikari.connection-init-sql=SET search_path TO dashboard_integration"
})
class DashboardIntegrationTest {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired IngestionService ingestion;

    @BeforeEach
    void reset() {
        jdbc.execute("TRUNCATE opportunity_notifications, application_reminders, applications, application_history, saved_jobs, listings, jobs, ingestion_source_state, ingestion_runs");
        jdbc.update("UPDATE sources SET enabled = true, last_success_at = null WHERE is_demo");
    }

    private JsonNode read() throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/dashboard")).build();
        var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("cache-control")).contains("no-store");
        assertThat(response.body()).doesNotContain("permissionRef", "applyUrl", "internal-synthetic-fixture");
        return new JsonMapper().readTree(response.body());
    }

    @Test
    void emptyCatalogDoesNotStartIngestion() throws Exception {
        var data = read();
        assertThat(data.get("openJobs").asInt()).isZero();
        assertThat(data.get("recentJobs").size()).isZero();
        assertThat(data.at("/sources/2/code").asString()).isEqualTo("JOOBLE_TR");
        assertThat(data.at("/sources/2/available").asBoolean()).isFalse();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM ingestion_runs", Integer.class)).isZero();
    }

    @Test
    void countsUniquePermittedJobsBeforeLimitingAndHonorsRevocation() throws Exception {
        ingestion.ingest("DEMO_JSON");
        ingestion.ingest("DEMO_FEED");
        var data = read();
        assertThat(data.get("openJobs").asInt()).isEqualTo(17);
        assertThat(data.get("internships").asInt()).isEqualTo(7);
        assertThat(data.get("cities").asInt()).isEqualTo(3);
        assertThat(data.get("recentJobs").size()).isEqualTo(5);
        for (var job : data.get("recentJobs")) assertThat(job.get("isDemo").asBoolean()).isTrue();
        jdbc.update("UPDATE sources SET enabled = false WHERE code = 'DEMO_JSON'");
        assertThat(read().get("openJobs").asInt()).isEqualTo(10);
        jdbc.update("UPDATE listings SET active = false WHERE external_id = 'feed-10'");
        jdbc.update("UPDATE listings SET expires_at = now() WHERE external_id = 'feed-11'");
        jdbc.update("UPDATE jobs SET closed_at = now() WHERE id IN (SELECT job_id FROM listings WHERE external_id = 'feed-12')");
        assertThat(read().get("openJobs").asInt()).isEqualTo(7);
        jdbc.update("UPDATE sources SET enabled = false WHERE is_demo");
        assertThat(read().get("openJobs").asInt()).isZero();
    }
}
