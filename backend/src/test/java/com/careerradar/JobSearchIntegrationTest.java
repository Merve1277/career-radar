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
        "spring.flyway.default-schema=search_integration",
        "spring.flyway.schemas=search_integration",
        "spring.datasource.hikari.connection-init-sql=SET search_path TO search_integration"
})
class JobSearchIntegrationTest {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired IngestionService ingestion;

    @BeforeEach
    void reset() {
        jdbc.execute("TRUNCATE opportunity_notifications, application_reminders, applications, application_history, saved_jobs, listings, jobs, ingestion_source_state, ingestion_runs");
        jdbc.update("UPDATE sources SET enabled = true, last_success_at = null WHERE is_demo");
        ingestion.ingest("DEMO_JSON");
        ingestion.ingest("DEMO_FEED");
    }

    private JsonNode get(String query, int status) throws Exception {
        return read("jobs?" + query, status);
    }

    private JsonNode read(String path, int status) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/" + path)).build();
        var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.body()).doesNotContain("permissionRef", "applyUrl", "dedupKey", "internal-synthetic-fixture");
        return new JsonMapper().readTree(response.body());
    }

    private int count(String query) throws Exception {
        return get(query, 200).get("totalItems").asInt();
    }

    @Test
    void searchesFieldsAndCombinesFiltersOnOneListing() throws Exception {
        assertThat(count("q=Java%20Intern")).isEqualTo(2);
        assertThat(count("q=STUDIO%203")).isEqualTo(5);
        assertThat(count("q=tyPescript")).isEqualTo(8);
        assertThat(count("skill=java&skill=sql")).isEqualTo(9);
        assertThat(count("skill=java&skill=typescript")).isZero();
        assertThat(count("q=sql&cityCode=35&level=INTERN&employmentType=INTERNSHIP&workMode=HYBRID")).isEqualTo(2);
        assertThat(count("employmentType=PART_TIME&workMode=REMOTE")).isEqualTo(3);
        assertThat(count("level=JUNIOR&employmentType=INTERNSHIP")).isZero();
        assertThat(count("q=%25")).isZero();
        assertThat(count("q=%27%20OR%201%3D1--")).isZero();
    }

    @Test
    void foldsTurkishLettersAndRespectsSourceRevocation() throws Exception {
        jdbc.update("UPDATE listings SET title = 'Demo — İzmir İstanbul Işık', normalized_title = 'demo — izmir istanbul ışık' WHERE external_id = 'json-0'");
        assertThat(count("q=IZMIR")).isOne();
        assertThat(count("q=istanbul")).isOne();
        assertThat(count("q=%C4%B1%C5%9F%C4%B1k")).isOne();
        jdbc.update("UPDATE sources SET enabled = false WHERE code = 'DEMO_JSON'");
        assertThat(count("q=IZMIR")).isZero();
        assertThat(count("")).isEqualTo(10);
        jdbc.update("UPDATE sources SET enabled = false WHERE is_demo");
        assertThat(count("")).isZero();
    }

    @Test
    void paginatesStableUniqueJobsAndKeepsIdentifiersOnRefresh() throws Exception {
        var first = get("size=6", 200);
        assertThat(first.get("totalPages").asInt()).isEqualTo(3);
        assertThat(first.get("hasNext").asBoolean()).isTrue();
        var ids = new java.util.HashSet<String>();
        for (int page = 0; page < 3; page++) {
            var result = get("size=6&page=" + page, 200);
            for (var job : result.get("items")) {
                assertThat(job.get("isDemo").asBoolean()).isTrue();
                assertThat(ids.add(job.get("id").asString())).isTrue();
                String title = job.get("title").asString();
                assertThat(job.get("level").asString()).isEqualTo(title.contains("Intern") ? "INTERN"
                        : title.contains("Junior") ? "JUNIOR" : "NEW_GRAD");
            }
        }
        assertThat(ids).hasSize(17);
        assertThat(get("page=3&size=6", 200).get("totalItems").asInt()).isEqualTo(17);
        assertThat(get("sort=OLDEST", 200).at("/items/16/id")).isEqualTo(first.at("/items/0/id"));
        assertThat(get("sort=TITLE", 200).at("/items/0/title").asString()).endsWith("Cloud Intern");
        ingestion.ingest("DEMO_JSON");
        ingestion.ingest("DEMO_FEED");
        for (var job : get("", 200).get("items")) assertThat(ids).contains(job.get("id").asString());
    }

    @Test
    void rejectsMalformedAndAmbiguousParameters() throws Exception {
        assertThat(get("size=50", 200).get("size").asInt()).isEqualTo(50);
        assertThat(get("page=2147483647&size=50", 200).get("totalItems").asInt()).isEqualTo(17);
        for (String query : java.util.List.of("page=%2B1", "size=1e1", "page=2147483648", "page=", "size=51", "page=-1", "size=0", "cityCode=82", "sort=title%3B",
                "level=CEO", "employmentType=BAD", "workMode=BAD", "page=1&page=2", "q=" + "x".repeat(101))) {
            assertThat(get(query, 400).get("code").asString()).isEqualTo("INVALID_FILTER");
        }
    }

    @Test
    void detailsUseOnlyPermittedActiveSourcesAndNeverExposeApplications() throws Exception {
        String id = jdbc.queryForObject("SELECT job_id::text FROM listings WHERE external_id = 'json-7'", String.class);
        String path = "jobs/" + id;
        var detail = read(path, 200);
        assertThat(detail.at("/job/id").asString()).isEqualTo(id);
        assertThat(detail.at("/job/isDemo").asBoolean()).isTrue();
        assertThat(detail.get("sources").size()).isEqualTo(2);
        assertThat(detail.get("description").isNull()).isTrue();
        assertThat(detail.get("requirements").isNull()).isTrue();
        jdbc.update("UPDATE sources SET enabled = false WHERE code = 'DEMO_FEED'");
        jdbc.update("UPDATE listings SET description = 'Demo text', requirements = 'Demo skills' WHERE external_id = 'json-7'");
        var single = read(path, 200);
        assertThat(single.get("sources").size()).isOne();
        assertThat(single.get("description").asString()).isEqualTo("Demo text");
        assertThat(single.get("requirements").asString()).isEqualTo("Demo skills");
        jdbc.update("UPDATE listings SET expires_at = now() WHERE external_id = 'json-7'");
        assertThat(read(path, 404).get("code").asString()).isEqualTo("JOB_NOT_FOUND");
        read("jobs/not-a-uuid", 404);
        read("jobs/" + java.util.UUID.randomUUID(), 404);
    }

    @Test
    void directorySeparatesProvidersAndWithholdsUnreviewedAddresses() throws Exception {
        var entries = read("source-directory", 200);
        assertThat(entries.size()).isEqualTo(28);
        int links = 0;
        for (var entry : entries) {
            assertThat(entry.get("category").asString()).isIn("BANK", "DEFENSE", "TECHNOLOGY", "TECHNOPARK", "PUBLIC");
            if (entry.get("status").asString().equals("UNVERIFIED")) {
                assertThat(entry.get("officialUrl").isNull()).isTrue();
            } else {
                assertThat(entry.get("officialUrl").asString()).startsWith("https://");
                links++;
            }
        }
        assertThat(links).isEqualTo(26);
        var original = jdbc.queryForObject("SELECT official_url FROM sources WHERE code = 'AKBANK'", String.class);
        try {
            jdbc.update("UPDATE sources SET official_url = 'https://example.invalid/' WHERE code = 'AKBANK'");
            assertThat(read("source-directory", 200).toString()).doesNotContain("example.invalid");
        } finally {
            jdbc.update("UPDATE sources SET official_url = ? WHERE code = 'AKBANK'", original);
        }
    }
}
