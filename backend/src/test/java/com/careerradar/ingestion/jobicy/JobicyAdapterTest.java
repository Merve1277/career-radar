package com.careerradar.ingestion.jobicy;

import com.careerradar.catalog.*;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.*;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;
import static com.careerradar.ingestion.jobicy.JobicyAdapter.*;

class JobicyAdapterTest {
    private static final String ROOT = "https://jobicy.com/api/jobs";
    private static final String LOCATIONS = """
            {"locations":[{"geoName":"Türkiye","geoSlug":"turkiye"}]}
            """;
    private static final String ROW = """
            {"id":42,"url":"https://jobicy.com/jobs/42-example","jobTitle":"Test developer",
             "companyName":"Demo","jobGeo":"Türkiye","jobLevelSlugs":["entry-level","junior"],
             "jobTypeSlugs":["full-time"],"pubDate":"2026-01-01T00:00:00+00:00",
             "jobDescription":"<p>Java &amp; SQL</p><script>bad()</script><img src='x'>"}
            """;
    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final java.util.concurrent.atomic.AtomicLong ticks = new java.util.concurrent.atomic.AtomicLong();
    private final JobicyAdapter adapter = new JobicyAdapter(builder.build(), new JobNormalizer(),
                new PilotBudget(() -> ticks.addAndGet(61_000_000_000L)));

    private void expect(String suffix, String body) {
        server.expect(requestTo(ROOT + suffix)).andExpect(method(HttpMethod.GET))
                .andExpect(headerDoesNotExist(HttpHeaders.AUTHORIZATION))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
    }

    private void feed(String... rows) {
        expect("?count=10&geo=turkiye&industry=" + TECHNOLOGY,
                "{\"success\":true,\"jobCount\":" + rows.length + ",\"jobs\":[" + String.join(",", rows) + "]}");
    }

    @Test void repeatedImportsAndStatusTransitions(@TempDir Path path) throws Exception {
        expect("?get=locations", LOCATIONS);
        feed(ROW);
        for (String status : List.of("active","closed"))
            expect("/status?ids=42", "{\"success\":true,\"jobs\":[{\"id\":42,\"status\":\"" + status + "\"}]}");
        adapter.validateLocations();
        Batch batch = adapter.fetch(false, 10);
        var store = new JobicyPilotStore(path);
        assertThat(store.ingest(batch)).isZero();
        assertThat(store.accepted()).isEmpty();
        store.refresh(adapter);
        store = new JobicyPilotStore(path);
        assertThat(store.ingest(batch)).isOne();
        assertThat(store.entries()).hasSize(1);
        var entry = store.accepted().get(0);
        assertThat(entry.description()).isEqualTo("Java & SQL");
        assertThat(entry.hit().job().level()).isEqualTo(JobLevel.JUNIOR);
        assertThat(entry.hit().job().employmentType()).isEqualTo(EmploymentType.FULL_TIME);
        assertThat(entry.hit().job().cityCode()).isNull();
        assertThat(entry.hit().job().workMode()).isEqualTo(WorkMode.REMOTE);
        assertThat(entry.hit().originalSource()).isEqualTo("Jobicy");
        assertThat(entry.hit().applyUrl()).isEqualTo("https://jobicy.com/jobs/42-example");
        store.ingest(new Batch(0,0,List.of(),null));
        assertThat(store.accepted()).hasSize(1);
        store.refresh(adapter);
        store.ingest(batch);
        assertThat(store.entries().get(0).availability()).isEqualTo(Availability.CLOSED);
        assertThat(store.accepted()).isEmpty();
        expectUnknownStatus(store);
        assertThat(store.entries().get(0).availability()).isEqualTo(Availability.UNKNOWN);
        assertThat(store.accepted()).isEmpty();
        server.verify();
    }

    private void expectUnknownStatus(JobicyPilotStore store) throws Exception {
        var next = RestClient.builder();
        var transport = MockRestServiceServer.bindTo(next).build();
        transport.expect(requestTo(ROOT + "/status?ids=42")).andRespond(withSuccess(
                "{\"success\":true,\"jobs\":[{\"id\":42,\"status\":\"unknown\"}]}", MediaType.APPLICATION_JSON));
        store.refresh(new JobicyAdapter(next.build(), new JobNormalizer()));
        transport.verify();
    }

    @Test void limitsAllAttemptsAndRequestedRows() {
        var budget = new PilotBudget(ticks::get);
        budget.reserve(0);
        assertThatThrownBy(() -> budget.reserve(10)).hasMessage("PILOT_INTERVAL");
        ticks.set(60_000_000_000L);
        budget.reserve(20);
        assertThatThrownBy(() -> budget.reserve(1)).hasMessage("PILOT_LIMIT");
        ticks.addAndGet(60_000_000_000L);
        budget.reserve(0);
        ticks.addAndGet(60_000_000_000L);
        budget.reserve(0);
        assertThatThrownBy(() -> budget.reserve(0)).hasMessage("PILOT_LIMIT");
    }

    @Test void rejectsUnsafeUrlsAndDoesNotInferEligibilityFromEurope() {
        expect("?get=locations", LOCATIONS);
        feed(ROW.replace("Türkiye","Europe"), ROW.replace("jobicy.com","example.org"),
             ROW.replace("Türkiye","Anywhere").replace("Java","Based in EMEA"),
             ROW.replace("Türkiye","Anywhere"));
        adapter.validateLocations();
        var batch = adapter.fetch(false,10);
        assertThat(batch.invalid()).isOne();
        assertThat(batch.entries()).extracting(Entry::eligibility)
                .containsExactly(Eligibility.UNCONFIRMED, Eligibility.UNCONFIRMED, Eligibility.WORLDWIDE);
        server.verify();
    }

    @Test void taxonomyRequired() {
        expect("?get=locations", "{\"locations\":[]}");
        assertThatThrownBy(adapter::validateLocations).hasMessage("UNKNOWN_LOCATION");
        assertThatThrownBy(() -> adapter.fetch(false,10)).hasMessage("INVALID_REQUEST");
        server.verify();
    }

    @Test void stopsWithoutRetry() {
        server.expect(requestTo(ROOT + "?get=locations")).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS)
                .header("Retry-After","600"));
        assertThatThrownBy(adapter::validateLocations).hasMessageContaining("600");
        assertThatThrownBy(adapter::validateLocations).hasMessage("PILOT_STOPPED");
        server.verify();
    }

    @Test void restrictionsOverrideCountryLabels() {
        assertThat(classify("Türkiye", "US only")).isEqualTo(Eligibility.UNCONFIRMED);
        assertThat(classify("Anywhere", "Must be located in Germany")).isEqualTo(Eligibility.UNCONFIRMED);
        assertThat(classify("EMEA", "Remote")).isEqualTo(Eligibility.UNCONFIRMED);
    }

    @Test void parsesRetryAfterInBothHttpFormats() {
        assertThat(JobicyFeed.retryAfter("90")).isAfter(java.time.Instant.now().plusSeconds(85));
        assertThat(JobicyFeed.retryAfter("Wed, 23 Dec 2026 12:00:00 GMT"))
                .isEqualTo(java.time.Instant.parse("2026-12-23T12:00:00Z"));
        assertThat(JobicyFeed.retryAfter("invalid")).isNull();
    }
    @Test void cursorIsOpaqueAndCannotChangeFiltersOrLoop() {
        String query = "?count=10&geo=turkiye&industry=" + TECHNOLOGY;
        String body = """
            {"success":true,"jobCount":0,"jobs":[],"hasMore":true,"nextCursor":"a+/=&geo"}
            """;
        expect("?get=locations", LOCATIONS);
        expect(query, body);
        expect(query + "&cursor=a%2B%2F%3D%26geo", body);
        adapter.validateLocations();
        String next = adapter.fetch(false, 10).nextCursor();
        assertThatThrownBy(() -> adapter.fetch(false, 10, next)).hasMessage("INVALID_CONTINUATION");
        server.verify();
    }
}
