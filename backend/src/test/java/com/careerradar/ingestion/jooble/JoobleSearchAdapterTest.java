package com.careerradar.ingestion.jooble;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import com.careerradar.catalog.JobNormalizer;
import com.careerradar.catalog.JobSource;
import com.careerradar.catalog.SourceKind;
import com.careerradar.catalog.SourceRegistry;
import com.careerradar.catalog.SourceStatus;
import com.careerradar.ingestion.JobSearchQuery;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(OutputCaptureExtension.class)
class JoobleSearchAdapterTest {
    // Generated per test, not read from any environment or printed by assertions.
    private final String fakeKey = UUID.randomUUID().toString();
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-20T10:00:00Z"), ZoneOffset.UTC);
    private static final JobSearchQuery QUERY = new JobSearchQuery("java", "Ankara", 2, 10);
    private static final String SUCCESS = """
            {"totalCount":12,"jobs":[{"id":101,"title":"  Java   Stajyeri  ",
            "company":"DEMO IŞIK","location":"IZMIR","link":"https://tr.jooble.org/jdp/101?ref=demo",
            "source":"Demo Fictional Board","type":"Full-time","salary":"","snippet":"<b>Demo</b>",
            "updated":"2026-12-20T09:00:00.123","futureField":true}]}
            """;

    private final UUID sourceId = UUID.randomUUID();
    private final SourceRegistry registry = mock(SourceRegistry.class);
    private final JoobleQuota quota = mock(JoobleQuota.class);
    private final AtomicInteger calls = new AtomicInteger();
    private final AtomicReference<String> requestPath = new AtomicReference<>();
    private final AtomicReference<String> requestMethod = new AtomicReference<>();
    private final AtomicReference<String> requestBody = new AtomicReference<>();
    private final AtomicReference<String> contentType = new AtomicReference<>();
    private HttpServer server;
    private ExecutorService executor;
    private URI origin;
    private JoobleSearchAdapter adapter;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        executor = Executors.newCachedThreadPool();
        server.setExecutor(executor);
        origin = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
        when(registry.findByCode("JOOBLE_TR")).thenReturn(Optional.of(source(true, SourceStatus.VERIFIED,
                LocalDate.of(2026, 12, 31))));
        adapter = createAdapter(origin, Duration.ofSeconds(2), () -> fakeKey);
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
        executor.shutdownNow();
    }

    @Test
    void rehearsesThreeFirstPagesUsingOnlyLoopbackAndReportsCountsNotContent() throws IOException {
        respond(200, SUCCESS, null);
        var pages = JooblePilotReview.PLAN.stream().map(adapter::search).toList();
        assertThat(calls.get()).isEqualTo(3);
        assertThat(pages).allMatch(page -> page.page() == 1 && page.size() == 10);
        var summary = JooblePilotReview.summarize(pages);
        assertThat(summary).isEqualTo(new JooblePilotReview.Summary(3, 3, 1, 2, 0, 0, 1, 0));
        assertThat(summary.toString()).doesNotContain("IŞIK", "Jooble.org", "ref=demo", "Fictional");
        assertThatThrownBy(() -> JooblePilotReview.summarize(java.util.Collections.nCopies(4, pages.get(0))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(calls.get()).isEqualTo(3);
    }

    @Test
    void pilotReportsMissingAttributionAndLocationWithoutInferringEligibility() throws IOException {
        respond(200, SUCCESS.replace("Demo Fictional Board", "").replace("IZMIR", ""), null);
        var page = adapter.search(JooblePilotReview.PLAN.get(0));
        assertThat(JooblePilotReview.summarize(List.of(page)))
                .isEqualTo(new JooblePilotReview.Summary(1, 1, 1, 0, 1, 1, 0, 0));
    }

    @Test
    void pilotStopsOnInvalidFirstPageWithoutFetchingAnotherOrFollowingLinks() throws IOException {
        respond(200, SUCCESS.replace("tr.jooble.org", "unapproved.invalid"), null);
        assertThatThrownBy(() -> JooblePilotReview.PLAN.stream().map(adapter::search).toList())
                .isInstanceOf(JoobleException.class);
        assertThat(calls.get()).isOne();
    }

    @Test
    void mapsOfficialRequestAndResponseContractWithoutInventingFields() throws IOException {
        respond(200, SUCCESS, null);
        var result = adapter.search(QUERY);
        assertThat(result.totalCount()).isEqualTo(12);
        assertThat(result.page()).isEqualTo(2);
        assertThat(result.size()).isEqualTo(10);
        assertThat(result.jobs()).hasSize(1);
        var hit = result.jobs().get(0);
        assertThat(hit.job().externalId()).isEqualTo("101");
        assertThat(hit.job().title()).isEqualTo("Java Stajyeri");
        assertThat(hit.job().normalizedCompany()).isEqualTo("demo ışık");
        assertThat(hit.job().cityCode()).isEqualTo("35");
        assertThat(hit.job().postedAt()).isNull();
        assertThat(hit.job().expiresAt()).isNull();
        assertThat(hit.job().workMode()).isNull();
        assertThat(hit.job().level()).isNull();
        assertThat(hit.job().skills()).isEmpty();
        assertThat(hit.job().dedupKey()).isNull();
        assertThat(hit.applyUrl()).isEqualTo("https://tr.jooble.org/jdp/101?ref=demo");
        assertThat(hit.originalSource()).isEqualTo("Demo Fictional Board");
        assertThat(hit.sourceCode()).isEqualTo("JOOBLE_TR");
        assertThat(requestMethod.get()).isEqualTo("POST");
        assertThat(requestPath.get().equals("/api/" + fakeKey)).isTrue();
        assertThat(contentType.get()).startsWith("application/json");
        var json = JsonMapper.builder().build().readTree(requestBody.get());
        assertThat(json.get("keywords").asText()).isEqualTo("java");
        assertThat(json.get("location").asText()).isEqualTo("Ankara");
        assertThat(json.get("page").asInt()).isEqualTo(2);
        assertThat(json.get("ResultOnPage").asInt()).isEqualTo(10);
        assertThat(requestBody.get().contains(fakeKey)).isFalse();
        verify(quota).reserve(sourceId, CLOCK.instant());
    }

    @Test
    void emptySearchIsSuccessfulNotAnIngestionFailure() throws IOException {
        respond(200, "{\"totalCount\":0,\"jobs\":[]}", null);
        assertThat(adapter.search(QUERY).jobs()).isEmpty();
        assertThat(calls.get()).isEqualTo(1);
    }

    @Test
    void rejectsMalformedJsonWithoutRetainingProviderError() throws IOException {
        respond(200, "{\"broken\":\"" + fakeKey + "\",", null);
        assertFailure(JoobleError.INVALID_RESPONSE);
    }

    @Test
    void rejectsMissingRequiredFieldsAndInvalidCompany() throws IOException {
        respond(200, "{\"totalCount\":1,\"jobs\":[{\"id\":1,\"title\":\"Demo\"}]}", null);
        assertFailure(JoobleError.INVALID_RESPONSE);
    }

    @Test
    void rejectsInconsistentCounts() throws IOException {
        respond(200, SUCCESS.replace("\"totalCount\":12", "\"totalCount\":0"), null);
        assertFailure(JoobleError.INVALID_RESPONSE);
    }

    @Test
    void rejectsNonJoobleLinks() throws IOException {
        respond(200, SUCCESS.replace("https://tr.jooble.org/jdp/101", "https://example.invalid/jdp/101"), null);
        assertFailure(JoobleError.INVALID_RESPONSE);
    }

    @Test
    void rejectsFractionalIdentifier() throws IOException {
        respond(200, SUCCESS.replace("\"id\":101", "\"id\":101.5"), null);
        assertFailure(JoobleError.INVALID_RESPONSE);
    }

    @Test
    void rejectsUnexpectedContentType() throws IOException {
        respondWithType(200, SUCCESS, null, "text/html");
        assertFailure(JoobleError.INVALID_RESPONSE);
    }

    @Test
    void rejectsOversizedResponse() throws IOException {
        respond(200, " ".repeat(1_048_577), null);
        assertFailure(JoobleError.INVALID_RESPONSE);
    }

    @Test
    void authenticationFailureDisablesFutureRequestsInQuotaState(CapturedOutput output) throws IOException {
        respond(403, "{\"error\":\"" + fakeKey + "\"}", null);
        Logger logger = (Logger) LoggerFactory.getLogger("org.springframework.web.client");
        Logger transportLogger = (Logger) LoggerFactory.getLogger("org.springframework.http.client");
        Level previous = logger.getLevel();
        Level previousTransport = transportLogger.getLevel();
        logger.setLevel(Level.TRACE);
        transportLogger.setLevel(Level.TRACE);
        try {
            assertFailure(JoobleError.ACCESS_DENIED);
            assertThat(output.getAll().contains(fakeKey)).isFalse();
        } finally {
            logger.setLevel(previous);
            transportLogger.setLevel(previousTransport);
        }
        verify(quota).accessDenied(sourceId);
        assertThat(calls.get()).isEqualTo(1);
    }

    @Test
    void handles401AsAuthenticationFailure() throws IOException {
        respond(401, "Unauthorized", null);
        assertFailure(JoobleError.ACCESS_DENIED);
        verify(quota).accessDenied(sourceId);
    }

    @Test
    void rateLimitWithoutHeaderWaitsUntilNextUtcDayWithoutRetrying() throws IOException {
        respond(429, "Rate limited", null);
        var failure = assertFailure(JoobleError.RATE_LIMITED);
        assertThat(failure.retryAt()).isEqualTo(Instant.parse("2026-12-21T00:00:00Z"));
        verify(quota).rateLimited(sourceId, failure.retryAt());
        assertThat(calls.get()).isEqualTo(1);
    }

    @Test
    void honorsLongerRetryAfterSeconds() throws IOException {
        respond(429, "Rate limited", "86400");
        var failure = assertFailure(JoobleError.RATE_LIMITED);
        assertThat(failure.retryAt()).isEqualTo(Instant.parse("2026-12-21T10:00:00Z"));
        verify(quota).rateLimited(sourceId, failure.retryAt());
    }

    @Test
    void honorsRetryAfterHttpDate() throws IOException {
        respond(429, "Rate limited", "Tue, 22 Dec 2026 10:00:00 GMT");
        var failure = assertFailure(JoobleError.RATE_LIMITED);
        assertThat(failure.retryAt()).isEqualTo(Instant.parse("2026-12-22T10:00:00Z"));
    }

    @Test
    void networkFailureDoesNotExposeTransportException() {
        server.start();
        server.stop(0);
        assertFailure(JoobleError.NETWORK_FAILURE);
        verify(quota).reserve(sourceId, CLOCK.instant());
    }

    @Test
    void timesOutOnSlowResponseWithoutRetrying() throws IOException {
        server.createContext("/api/", exchange -> {
            calls.incrementAndGet();
            try {
                Thread.sleep(1000);
                writeResponse(exchange, 200, SUCCESS, "application/json");
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                exchange.close();
            } catch (IOException disconnected) {
                exchange.close();
            }
        });
        server.start();
        adapter = createAdapter(origin, Duration.ofMillis(150), () -> fakeKey);
        assertFailure(JoobleError.TIMEOUT);
        assertThat(calls.get()).isLessThanOrEqualTo(1);
    }

    @Test
    void timesOutWhileReadingSlowResponseBody() throws IOException {
        server.createContext("/api/", exchange -> {
            calls.incrementAndGet();
            try (exchange) {
                byte[] bytes = SUCCESS.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes, 0, 1);
                exchange.getResponseBody().flush();
                Thread.sleep(1000);
                exchange.getResponseBody().write(bytes, 1, bytes.length - 1);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            } catch (IOException disconnected) {
                // Expected after the client deadline.
            }
        });
        server.start();
        adapter = createAdapter(origin, Duration.ofMillis(250), () -> fakeKey);
        assertFailure(JoobleError.TIMEOUT);
    }

    @Test
    void rejectsCredentialEchoEvenWhenJsonEscapesIt(CapturedOutput output) throws IOException {
        String escaped = "\\u" + String.format("%04x", (int) fakeKey.charAt(0)) + fakeKey.substring(1);
        respond(200, SUCCESS.replace("Demo Fictional Board", escaped), null);
        assertFailure(JoobleError.INVALID_RESPONSE);
        assertThat(output.getAll().contains(fakeKey)).isFalse();
    }

    @Test
    void refusesWireLoggingBeforeQuotaOrNetwork() {
        String property = "jdk.httpclient.HttpClient.log";
        String previous = System.getProperty(property);
        try {
            System.setProperty(property, "headers");
            assertFailure(JoobleError.UNSAFE_HTTP_LOGGING);
            verifyNoInteractions(quota);
            assertThat(calls.get()).isZero();
        } finally {
            if (previous == null) System.clearProperty(property);
            else System.setProperty(property, previous);
        }
    }

    @Test
    void rejectsDuplicateIdsWithinAResultPage() throws IOException {
        String row = SUCCESS.substring(SUCCESS.indexOf("[{") + 1, SUCCESS.lastIndexOf("}]") + 1);
        respond(200, "{\"totalCount\":2,\"jobs\":[" + row + "," + row + "]}", null);
        assertFailure(JoobleError.INVALID_RESPONSE);
    }

    @Test
    void neverFollowsRedirects() throws IOException {
        AtomicInteger redirected = new AtomicInteger();
        server.createContext("/redirected", exchange -> {
            redirected.incrementAndGet();
            writeResponse(exchange, 200, SUCCESS, "application/json");
        });
        server.createContext("/api/", exchange -> {
            calls.incrementAndGet();
            exchange.getResponseHeaders().set("Location", origin.resolve("/redirected").toString());
            writeResponse(exchange, 307, "", "application/json");
        });
        server.start();
        assertFailure(JoobleError.UPSTREAM_REJECTED);
        assertThat(redirected.get()).isZero();
    }

    @Test
    void doesNotRetryServerFailures() throws IOException {
        respond(503, "Unavailable", null);
        assertFailure(JoobleError.UPSTREAM_UNAVAILABLE);
        assertThat(calls.get()).isEqualTo(1);
    }

    @Test
    void permissionGateRunsBeforeCredentialLookupAndNetwork() {
        when(registry.findByCode("JOOBLE_TR")).thenReturn(Optional.of(source(false,
                SourceStatus.PERMISSION_REQUIRED, null)));
        adapter = createAdapter(origin, Duration.ofSeconds(2), () -> {
            throw new AssertionError("Credentials must not be read");
        });
        assertFailure(JoobleError.SOURCE_NOT_ALLOWED);
        verifyNoInteractions(quota);
        assertThat(calls.get()).isZero();
    }

    @Test
    void expiredPermissionIsRejectedBeforeNetwork() {
        when(registry.findByCode("JOOBLE_TR")).thenReturn(Optional.of(source(true,
                SourceStatus.VERIFIED, LocalDate.of(2026, 12, 19))));
        assertFailure(JoobleError.SOURCE_NOT_ALLOWED);
        verifyNoInteractions(quota);
    }

    @Test
    void refusesMissingAndInvalidCredentialsBeforeQuotaReservation() {
        adapter = createAdapter(origin, Duration.ofSeconds(2), () -> null);
        assertFailure(JoobleError.CREDENTIALS_MISSING);
        adapter = createAdapter(origin, Duration.ofSeconds(2), () -> "invalid/path");
        assertFailure(JoobleError.CREDENTIALS_INVALID);
        verifyNoInteractions(quota);
        assertThat(calls.get()).isZero();
    }

    @Test
    void quotaRejectionSkipsTransport() throws IOException {
        respond(200, SUCCESS, null);
        org.mockito.Mockito.doThrow(new JoobleException(JoobleError.RATE_LIMITED))
                .when(quota).reserve(eq(sourceId), any());
        assertFailure(JoobleError.RATE_LIMITED);
        assertThat(calls.get()).isZero();
        verify(quota, never()).rateLimited(any(), any());
    }

    private JoobleException assertFailure(JoobleError code) {
        var failure = catchThrowableOfType(() -> adapter.search(QUERY), JoobleException.class);
        assertThat(failure).isNotNull();
        assertThat(failure.code()).isEqualTo(code);
        assertThat(failure.getMessage()).isEqualTo(code.name());
        assertThat(failure.getCause()).isNull();
        assertThat(failure.toString().contains(fakeKey)).isFalse();
        return failure;
    }

    private JobSource source(boolean enabled, SourceStatus status, LocalDate reviewAt) {
        return new JobSource(sourceId, "JOOBLE_TR", "Jooble Türkiye", SourceKind.JOB_API,
                "https://tr.jooble.org/", status, false, enabled,
                enabled ? "synthetic-test-permission" : null, LocalDate.of(2026, 12, 19), reviewAt, null, false, 360);
    }

    private JoobleSearchAdapter createAdapter(URI endpoint, Duration timeout, Supplier<String> credential) {
        return new JoobleSearchAdapter(registry, new JobNormalizer(),
                new JoobleHttpClient(endpoint, Duration.ofSeconds(2), timeout, CLOCK),
                quota, credential, CLOCK);
    }

    private void respond(int status, String body, String retryAfter) throws IOException {
        respondWithType(status, body, retryAfter, "application/json");
    }

    private void respondWithType(int status, String body, String retryAfter, String type) throws IOException {
        server.createContext("/api/", exchange -> {
            calls.incrementAndGet();
            requestPath.set(exchange.getRequestURI().getRawPath());
            requestMethod.set(exchange.getRequestMethod());
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            contentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
            if (retryAfter != null) exchange.getResponseHeaders().set("Retry-After", retryAfter);
            writeResponse(exchange, status, body, type);
        });
        server.start();
    }

    private void writeResponse(HttpExchange exchange, int status, String body, String type) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        try (exchange) {
            exchange.getResponseHeaders().set("Content-Type", type);
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
        }
    }
}
