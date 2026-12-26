package com.careerradar.identity;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.profiles.active=local-live",
        "spring.flyway.default-schema=identity_integration",
        "spring.flyway.schemas=identity_integration",
        "spring.datasource.hikari.connection-init-sql=SET search_path TO identity_integration",
        "server.servlet.session.cookie.secure=false"
})
@Import(IdentityIntegrationTest.Provider.class)
class IdentityIntegrationTest {
    @LocalServerPort int port;
    @Autowired AccountStore accounts;
    @Autowired Stub stub;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    @Test
    void staleSessionWithMissingAccountIsInvalidated() throws Exception {
        var client = browser();
        login(client, UUID.randomUUID().toString(), true);
        UUID id = UUID.fromString(field(client, "/api/v1/me", "id"));
        String token = field(client, "/api/v1/session", "csrfToken");
        assertThat(put(client, token, "{}").statusCode()).isEqualTo(200);
        ingestion.ingest("DEMO_JSON");
        String job = JSON.readTree(request(client, "/api/v1/jobs?view=DEMO", null).body()).get("items").get(0).get("id").asString();
        assertThat(client.send(bookmark("PUT", job, token), HttpResponse.BodyHandlers.discarding()).statusCode()).isEqualTo(204);
        var record = client.send(tracking("POST", "", token, PLAN), HttpResponse.BodyHandlers.ofString());
        UUID application = UUID.fromString(JSON.readTree(record.body()).get("id").asString());
        jdbc.update("DELETE FROM accounts WHERE id = ?", id);
        for (String table : new String[]{"career_profiles", "saved_jobs", "applications"}) {
            assertThat(jdbc.queryForObject("SELECT count(*) FROM " + table + " WHERE account_id=?", Integer.class, id)).isZero();
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM application_history WHERE application_id=?",
                Integer.class, application)).isZero();
        assertThat(request(client, "/api/v1/jobs/" + job, null).statusCode()).isEqualTo(200);
        assertThat(request(client, "/api/v1/me", null).statusCode()).isEqualTo(401);
        assertThat(request(client, "/api/v1/me/profile", null).statusCode()).isEqualTo(401);
    }

    private static final JsonMapper JSON = new JsonMapper();

    @TestConfiguration
    static class Provider {
        @Bean(destroyMethod = "close")
        Stub stub() throws Exception {
            return new Stub();
        }

        @Bean
        ClientRegistrationRepository clients(Stub stub) {
            return new InMemoryClientRegistrationRepository(ClientRegistration.withRegistrationId("career")
                    .clientId("synthetic-client").clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
                    .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                    .redirectUri("{baseUrl}/login/oauth2/code/career").scope("openid")
                    .issuerUri(stub.issuer).authorizationUri(stub.issuer + "/authorize")
                    .tokenUri(stub.issuer + "/token").jwkSetUri(stub.issuer + "/jwks")
                    .userNameAttributeName("sub").build());
        }
    }

    // Ephemeral keys and a loopback-only provider exercise the real Spring callback filters.
    static class Stub implements AutoCloseable {
        final HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        final String issuer = "http://127.0.0.1:" + server.getAddress().getPort();
        final RSAKey key = new RSAKeyGenerator(2048).keyID("fixture").generate();
        final AtomicReference<String> nonce = new AtomicReference<>();
        final AtomicReference<String> subject = new AtomicReference<>();

        Stub() throws Exception {
            server.createContext("/jwks", exchange -> send(exchange, new JWKSet(key.toPublicJWK()).toString()));
            server.createContext("/token", exchange -> {
                try {
                    Instant now = Instant.now();
                    var claims = new JWTClaimsSet.Builder().issuer(issuer).subject(subject.get())
                            .audience("synthetic-client").issueTime(Date.from(now))
                            .expirationTime(Date.from(now.plusSeconds(300))).claim("nonce", nonce.get()).build();
                    var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("fixture").build(), claims);
                    jwt.sign(new RSASSASigner(key));
                    send(exchange, JSON.writeValueAsString(Map.of("access_token", UUID.randomUUID().toString(),
                            "token_type", "Bearer", "expires_in", 300, "id_token", jwt.serialize())));
                } catch (Exception failure) {
                    exchange.sendResponseHeaders(500, -1);
                    exchange.close();
                }
            });
            server.start();
        }

        private void send(HttpExchange exchange, String body) throws java.io.IOException {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (var output = exchange.getResponseBody()) {
                output.write(bytes);
            }
        }

        public void close() { server.stop(0); }
    }

    private HttpClient browser() {
        return HttpClient.newBuilder().cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL)).build();
    }

    private HttpResponse<String> request(HttpClient client, String path, String csrf) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
        if (path.endsWith("/logout")) request.POST(HttpRequest.BodyPublishers.noBody());
        if (csrf != null) request.header("X-CSRF-TOKEN", csrf);
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String field(HttpClient client, String path, String name) throws Exception {
        var response = request(client, path, null);
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("cache-control").orElseThrow()).contains("no-store");
        return JSON.readTree(response.body()).get(name).asString();
    }

    private String parameter(URI uri, String key) {
        for (String part : uri.getRawQuery().split("&")) {
            if (part.startsWith(key + "=")) return URLDecoder.decode(part.substring(key.length() + 1), StandardCharsets.UTF_8);
        }
        throw new AssertionError("Missing authorization parameter");
    }

    private String login(HttpClient client, String subject, boolean validNonce) throws Exception {
        var start = request(client, "/api/v1/auth/login", null);
        assertThat(start.statusCode()).isEqualTo(302);
        var redirect = request(client, start.headers().firstValue("location").orElseThrow(), null);
        var authorization = URI.create(redirect.headers().firstValue("location").orElseThrow());
        assertThat(parameter(authorization, "code_challenge_method")).isEqualTo("S256");
        assertThat(parameter(authorization, "prompt")).isEqualTo("login");
        stub.subject.set(subject);
        stub.nonce.set(validNonce ? parameter(authorization, "nonce") : UUID.randomUUID().toString());
        var callback = request(client, "/login/oauth2/code/career?code=" + UUID.randomUUID()
                + "&state=" + parameter(authorization, "state"), null);
        assertThat(callback.statusCode()).isEqualTo(302);
        return callback.headers().firstValue("location").orElseThrow();
    }

    @Test
    void sessionsAreIsolatedAndLogoutRequiresFreshCsrf() throws Exception {
        var first = browser();
        var second = browser();
        assertThat(request(first, "/api/v1/me", null).statusCode()).isEqualTo(401);
        String anonymous = field(first, "/api/v1/session", "csrfToken");
        assertThat(login(first, "test-one", true)).endsWith("/account");
        String id = field(first, "/api/v1/me", "id");
        assertThat(request(second, "/api/v1/me", null).statusCode()).isEqualTo(401);
        assertThat(login(second, "test-two", true)).endsWith("/account");
        String other = field(second, "/api/v1/me?id=" + id, "id");
        assertThat(other).isNotEqualTo(id);
        assertThat(request(first, "/api/v1/auth/logout", null).statusCode()).isEqualTo(403);
        assertThat(request(first, "/api/v1/auth/logout", anonymous).statusCode()).isEqualTo(403);
        String csrf = field(first, "/api/v1/session", "csrfToken");
        assertThat(request(second, "/api/v1/auth/logout", csrf).statusCode()).isEqualTo(403);
        assertThat(request(first, "/api/v1/auth/logout", csrf).statusCode()).isEqualTo(204);
        assertThat(request(first, "/api/v1/me", null).statusCode()).isEqualTo(401);
        assertThat(field(second, "/api/v1/me", "id")).isEqualTo(other);
        assertThat(login(first, "test-one", true)).endsWith("/account");
        assertThat(field(first, "/api/v1/me", "id")).isEqualTo(id);
    }

    @Test
    void invalidCallbacksCannotCreateSessions() throws Exception {
        var client = browser();
        assertThat(login(client, "invalid-nonce", false)).endsWith("/login?error=authentication");
        assertThat(request(client, "/api/v1/me", null).statusCode()).isEqualTo(401);
        var callback = request(client, "/login/oauth2/code/career?state=wrong&code=wrong", null);
        assertThat(callback.headers().firstValue("location").orElseThrow()).endsWith("/login?error=authentication");
        assertThat(request(client, "/api/v1/me", null).statusCode()).isEqualTo(401);
    }

    @Test
    void issuerAndSubjectAreBothPartOfIdentity() {
        var id = accounts.resolve("https://one.invalid", "fixture");
        assertThat(accounts.resolve("https://one.invalid", "fixture")).isEqualTo(id);
        assertThat(accounts.resolve("https://two.invalid", "fixture")).isNotEqualTo(id);
        assertThatThrownBy(() -> accounts.resolve("https://one.invalid", "")).isInstanceOf(IllegalArgumentException.class);
    }

    private static final String PROFILE = "/api/v1/me/profile";

    private HttpResponse<String> put(HttpClient client, String csrf, String body) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + PROFILE))
                .header("Content-Type", "application/json").PUT(HttpRequest.BodyPublishers.ofString(body));
        if (csrf != null) builder.header("X-CSRF-TOKEN", csrf);
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void profileBelongsOnlyToSessionAndSurvivesLogout() throws Exception {
        var first = browser();
        var second = browser();
        assertThat(request(first, PROFILE, null).statusCode()).isEqualTo(401);
        assertThat(put(first, field(first, "/api/v1/session", "csrfToken"), "{}").statusCode()).isEqualTo(401);
        String subject = UUID.randomUUID().toString();
        login(first, subject, true);
        login(second, UUID.randomUUID().toString(), true);
        String token = field(first, "/api/v1/session", "csrfToken");
        assertThat(put(first, null, "{}").statusCode()).isEqualTo(403);
        assertThat(put(second, token, "{}").statusCode()).isEqualTo(403);
        String body = """
                {"displayName":"Demo","skills":[" Java ","JAVA"],"cities":["34","34"],
                 "roles":["İş Analisti","iş analisti"],"workModes":["REMOTE"]}
                """;
        var saved = put(first, token, body);
        assertThat(saved.statusCode()).isEqualTo(200);
        assertThat(saved.body()).contains("\"skills\":[\"java\"]", "\"cities\":[\"34\"]", "\"roles\":[\"iş analisti\"]");
        assertThat(field(second, PROFILE, "displayName")).isEmpty();
        assertThat(put(second, field(second, "/api/v1/session", "csrfToken"),
                "{\"accountId\":\"" + field(first, "/api/v1/me", "id") + "\"}").statusCode()).isEqualTo(400);
        assertThat(field(first, PROFILE, "displayName")).isEqualTo("Demo");
        assertThat(put(first, token, "{\"displayName\":\"Edited\"}").statusCode()).isEqualTo(200);
        request(first, "/api/v1/auth/logout", token);
        assertThat(put(first, token, "{}").statusCode()).isEqualTo(403);
        login(first, subject, true);
        assertThat(field(first, PROFILE, "displayName")).isEqualTo("Edited");
    }

    @Test
    void rejectsInvalidProfileFields() throws Exception {
        var client = browser();
        login(client, "validation", true);
        String token = field(client, "/api/v1/session", "csrfToken");
        for (String body : new String[]{"{\"cities\":[\"82\"]}", "{\"skills\":[1]}", "{\"education\":\"INVALID\"}",
                "{\"experience\":\"OTHER\"}", "{\"workModes\":[\"INVALID\"]}", "{\"employmentTypes\":[\"INVALID\"]}",
                "{\"summary\":\"" + "x".repeat(601) + "\"}", "{\"roles\":[" + "\"a\",".repeat(10) + "\"b\"]}"}) {
            assertThat(put(client, token, body).statusCode()).isEqualTo(400);
        }
    }

    private static final String SAVED = "/api/v1/me/saved-jobs";
    @Autowired com.careerradar.ingestion.IngestionService ingestion;

    private HttpRequest bookmark(String method, String id, String token) {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + SAVED + "/" + id))
                .method(method, HttpRequest.BodyPublishers.noBody());
        if (token != null) builder.header("X-CSRF-TOKEN", token);
        return builder.build();
    }

    @Test
    void savedJobAccessAndBounds() throws Exception {
        var client = browser();
        var handler = HttpResponse.BodyHandlers.discarding();
        String missing = UUID.randomUUID().toString();
        assertThat(request(client, SAVED, null).statusCode()).isEqualTo(401);
        String anonymous = field(client, "/api/v1/session", "csrfToken");
        assertThat(client.send(bookmark("PUT", missing, anonymous), handler).statusCode()).isEqualTo(401);
        login(client, UUID.randomUUID().toString(), true);
        String csrf = field(client, "/api/v1/session", "csrfToken");
        for (String method : new String[]{"PUT", "DELETE"}) {
            assertThat(client.send(bookmark(method, missing, null), handler).statusCode()).isEqualTo(403);
        }
        assertThat(client.send(bookmark("PUT", missing, csrf), handler).statusCode()).isEqualTo(404);
        assertThat(client.send(bookmark("DELETE", missing, csrf), handler).statusCode()).isEqualTo(204);
        for (String params : new String[]{"?page=-1", "?size=51", "?size=0", "?sort=OTHER", "?page=bad"}) {
            assertThat(request(client, SAVED + params, null).statusCode()).isEqualTo(400);
        }
    }

    @Test
    void concurrentBookmarksAreUniqueOrderedAndPrivate() throws Exception {
        ingestion.ingest("DEMO_JSON");
        var first = browser();
        var second = browser();
        String subject = UUID.randomUUID().toString();
        login(first, subject, true);
        login(second, UUID.randomUUID().toString(), true);
        String token = field(first, "/api/v1/session", "csrfToken");
        var jobs = JSON.readTree(request(first, "/api/v1/jobs?view=DEMO", null).body()).get("items");
        String id = jobs.get(0).get("id").asString();
        String other = jobs.get(1).get("id").asString();
        var handler = HttpResponse.BodyHandlers.discarding();
        var save = bookmark("PUT", id, token);
        var requests = java.util.stream.IntStream.range(0, 8)
                .mapToObj(i -> first.sendAsync(save, handler)).toList();
        for (var future : requests) assertThat(future.join().statusCode()).isEqualTo(204);
        var saved = request(first, SAVED, null);
        assertThat(saved.headers().firstValue("Cache-Control").orElse("")).contains("no-store");
        var row = JSON.readTree(saved.body()).get("items").get(0);
        assertThat(first.send(bookmark("PUT", other, token), handler).statusCode()).isEqualTo(204);
        assertThat(first.send(save, handler).statusCode()).isEqualTo(204);
        var newest = JSON.readTree(request(first, SAVED + "?size=1", null).body());
        assertThat(newest.get("totalItems").asInt()).isEqualTo(2);
        assertThat(newest.get("totalPages").asInt()).isEqualTo(2);
        assertThat(newest.get("items").get(0).get("job").get("id").asString()).isEqualTo(other);
        for (String query : new String[]{"?size=1&page=1", "?sort=OLDEST&size=1"}) {
            assertThat(JSON.readTree(request(first, SAVED + query, null).body()).get("items").get(0)).isEqualTo(row);
        }
        String status = SAVED + "/status?ids=" + id + "," + other;
        assertThat(request(second, status, null).body()).isEqualTo("[]");
        assertThat(request(second, SAVED, null).body()).doesNotContain(id);
        var remove = bookmark("DELETE", id, field(second, "/api/v1/session", "csrfToken"));
        assertThat(second.send(remove, handler).statusCode()).isEqualTo(204);
        request(first, "/api/v1/auth/logout", token);
        login(first, subject, true);
        assertThat(request(first, status, null).body()).contains(id, other);
        remove = bookmark("DELETE", id, field(first, "/api/v1/session", "csrfToken"));
        assertThat(first.send(remove, handler).statusCode()).isEqualTo(204);
        assertThat(first.send(remove, handler).statusCode()).isEqualTo(204);
        assertThat(request(first, status, null).body()).contains(other).doesNotContain(id);
        UUID jobId = UUID.fromString(other);
        jdbc.update("UPDATE jobs SET closed_at = CURRENT_TIMESTAMP WHERE id = ?", jobId);
        try {
            assertThat(request(first, status, null).body()).isEqualTo("[]");
            assertThat(request(first, SAVED, null).body()).doesNotContain(other);
            var closed = bookmark("PUT", other, field(first, "/api/v1/session", "csrfToken"));
            assertThat(first.send(closed, handler).statusCode()).isEqualTo(404);
        } finally {
            jdbc.update("UPDATE jobs SET closed_at = NULL WHERE id = ?", jobId);
        }
        assertThat(request(first, status, null).body()).contains(other);
    }

    private static final String APPS = "/api/v1/me/applications";
    private static final String PLAN = """
            {"company":"Synthetic","position":"Developer","status":"PLANNED","notes":"private fixture"}
            """.strip();

    private HttpRequest tracking(String method, String path, String token, String json) {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + APPS + path))
                .header("Content-Type", "application/json").method(method, HttpRequest.BodyPublishers.ofString(json));
        if (token != null) builder.header("X-CSRF-TOKEN", token);
        return builder.build();
    }

    @Test
    void trackerOwnershipHistoryConcurrencyAndDeletion() throws Exception {
        var first = browser();
        var second = browser();
        var handler = HttpResponse.BodyHandlers.ofString();
        assertThat(request(first, APPS, null).statusCode()).isEqualTo(401);
        String subject = UUID.randomUUID().toString();
        login(first, subject, true);
        login(second, UUID.randomUUID().toString(), true);
        String token = field(first, "/api/v1/session", "csrfToken");
        String other = field(second, "/api/v1/session", "csrfToken");
        assertThat(first.send(tracking("POST", "", null, PLAN), handler).statusCode()).isEqualTo(403);
        var created = first.send(tracking("POST", "", token, PLAN), handler);
        assertThat(created.statusCode()).isEqualTo(201);
        String path = "/" + JSON.readTree(created.body()).get("id").asString();
        String edit = PLAN.replace("Developer", "Analyst").replace("}", ",\"version\":0}");
        assertThat(request(second, APPS, null).body()).doesNotContain("private fixture");
        assertThat(request(second, APPS + path, null).statusCode()).isEqualTo(404);
        assertThat(second.send(tracking("PUT", path, other, edit), handler).statusCode()).isEqualTo(404);
        assertThat(second.send(tracking("DELETE", path + "?version=0", other, ""), handler).statusCode()).isEqualTo(404);
        var updated = first.send(tracking("PUT", path, token, edit), handler);
        assertThat(updated.statusCode()).isEqualTo(200);
        assertThat(updated.body()).contains("Analyst");
        String transition = "{\"version\":1,\"status\":\"APPLIED\"}";
        assertThat(second.send(tracking("PATCH", path + "/status", other, transition), handler).statusCode()).isEqualTo(404);
        var change = tracking("PATCH", path + "/status", token, transition);
        var a = first.sendAsync(change, handler);
        var b = first.sendAsync(change, handler);
        assertThat(java.util.List.of(a.join().statusCode(), b.join().statusCode())).containsExactlyInAnyOrder(200, 409);
        assertThat(first.send(tracking("DELETE", path + "?version=1", token, ""), handler).statusCode()).isEqualTo(409);
        request(first, "/api/v1/auth/logout", token);
        login(first, subject, true);
        var detail = JSON.readTree(request(first, APPS + path, null).body());
        assertThat(detail.get("record").path("appliedOn").isNull()).isTrue();
        assertThat(detail.get("history").size()).isEqualTo(2);
        assertThat(detail.get("history").get(0).get("status").asString()).isEqualTo("APPLIED");
        assertThat(detail.get("history").get(1).get("changedAt").asString()).isNotBlank();
        assertThat(JSON.readTree(request(first, APPS, null).body()).get("counts").get("APPLIED").asInt()).isOne();
        token = field(first, "/api/v1/session", "csrfToken");
        assertThat(first.send(tracking("DELETE", path + "?version=2", token, ""), handler).statusCode()).isEqualTo(204);
        assertThat(request(first, APPS + path, null).statusCode()).isEqualTo(404);
    }

    @Test
    void trackerValidatesDatesLinksAndSavedOwnership() throws Exception {
        var client = browser();
        login(client, UUID.randomUUID().toString(), true);
        String token = field(client, "/api/v1/session", "csrfToken");
        var handler = HttpResponse.BodyHandlers.ofString();
        for (String extra : new String[]{"\"deadline\":\"2026-02-30\"", "\"appliedOn\":\"2999-01-01\"",
                "\"appliedOn\":\"2025-01-02\",\"interviewOn\":\"2025-01-01\"",
                "\"officialUrl\":\"http://demo.invalid\"", "\"officialUrl\":\"https://user@demo.invalid\"",
                "\"officialUrl\":\"javascript:void(0)\"", "\"officialUrl\":\"https://127.0.0.1/test\""}) {
            var invalid = tracking("POST", "", token, PLAN.replace("}", "," + extra + "}"));
            assertThat(client.send(invalid, handler).statusCode()).isEqualTo(400);
        }
        ingestion.ingest("DEMO_JSON");
        String job = JSON.readTree(request(client, "/api/v1/jobs?view=DEMO", null).body()).get("items").get(0).get("id").asString();
        var create = tracking("POST", "", token, PLAN.replace("}", ",\"jobId\":\"" + job + "\"}"));
        assertThat(client.send(create, handler).statusCode()).isEqualTo(404);
        assertThat(client.send(bookmark("PUT", job, token), handler).statusCode()).isEqualTo(204);
        assertThat(request(client, APPS + "/seed/" + job, null).statusCode()).isEqualTo(200);
        var saved = client.send(create, handler);
        assertThat(saved.statusCode()).isEqualTo(201);
        assertThat(JSON.readTree(saved.body()).get("demo").asBoolean()).isTrue();
        assertThat(client.send(create, handler).statusCode()).isEqualTo(409);
        assertThat(JSON.readTree(request(client, APPS, null).body()).get("demoCount").asInt()).isOne();
    }

    @Test
    void trackerRejectsInvalidWritesAndNeverConvertsDemoToReal() throws Exception {
        var client = browser();
        login(client, UUID.randomUUID().toString(), true);
        String token = field(client, "/api/v1/session", "csrfToken");
        var handler = HttpResponse.BodyHandlers.ofString();
        for (String invalid : new String[]{PLAN.replace("PLANNED", "SAVED"), PLAN.replace("Developer", " "),
                PLAN.replace("private fixture", "x".repeat(3001))}) {
            assertThat(client.send(tracking("POST", "", token, invalid), handler).statusCode()).isEqualTo(400);
        }
        String fixture = PLAN.replace("}", ",\"demo\":true,\"officialUrl\":\"https://example.invalid/jobs/demo\"}");
        var post = tracking("POST", "", token, fixture);
        var response = client.send(post, handler);
        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(client.send(post, handler).statusCode()).isEqualTo(409);
        String path = "/" + JSON.readTree(response.body()).get("id").asString();
        var edit = PLAN.replace("}", ",\"version\":0,\"demo\":false}");
        assertThat(client.send(tracking("PUT", path, null, edit), handler).statusCode()).isEqualTo(403);
        assertThat(client.send(tracking("DELETE", path + "?version=0", null, ""), handler).statusCode()).isEqualTo(403);
        assertThat(client.send(tracking("PATCH", path + "/status", null, "{}"), handler).statusCode()).isEqualTo(403);
        var saved = client.send(tracking("PUT", path, token, edit), handler);
        assertThat(JSON.readTree(saved.body()).get("demo").asBoolean()).isTrue();
        assertThat(client.send(tracking("PUT", path, token, edit), handler).statusCode()).isEqualTo(409);
        assertThat(JSON.readTree(request(client, APPS, null).body()).get("counts").get("PLANNED").asInt()).isZero();
    }

    @Autowired com.careerradar.catalog.JobicyCatalog live;

    @Test
    void realJobSurvivesRefreshAndTrackingSurvivesClosure() throws Exception {
        var first = browser();
        var second = browser();
        login(first, UUID.randomUUID().toString(), true);
        login(second, UUID.randomUUID().toString(), true);
        var token = field(first, "/api/v1/session", "csrfToken");
        var job = new com.careerradar.catalog.JobNormalizer().normalizeSearchResult(
                new com.careerradar.catalog.IncomingJob("123", "Developer", "Synthetic", null, null,
                        com.careerradar.catalog.WorkMode.REMOTE, java.util.List.of(), null, Instant.now(), null));
        java.util.function.Consumer<String> update = state -> live.ingest(java.util.List.of(
                new com.careerradar.catalog.JobicyCatalog.Record(job, "https://jobicy.com/jobs/123-test",
                    "Türkiye", "Offline fixture", "senior", "contract", "TURKIYE", state)), Instant.now());
        update.accept("ACTIVE");
        var path = "/api/v1/jobs?source=JOBICY&eligibility=TURKIYE";
        var items = JSON.readTree(request(first, path, null).body()).get("items");
        assertThat(items.size()).isOne();
        String id = items.get(0).get("id").asString();
        update.accept("ACTIVE");
        live.ingest(java.util.List.of(), Instant.now());
        assertThat(request(first, path, null).body()).contains(id);
        assertThat(request(first, "/api/v1/jobs?view=DEMO", null).body()).doesNotContain(id);
        var handler = HttpResponse.BodyHandlers.ofString();
        assertThat(first.send(bookmark("PUT", id, token), handler).statusCode()).isEqualTo(204);
        assertThat(request(second, APPS + "/seed/" + id, null).statusCode()).isEqualTo(404);
        var body = PLAN.replace("}", ",\"demo\":true,\"jobId\":\"" + id + "\"}");
        var created = first.send(tracking("POST", "", token, body), handler);
        assertThat(created.statusCode()).isEqualTo(201);
        assertThat(JSON.readTree(created.body()).get("demo").asBoolean()).isFalse();
        for (var state : java.util.List.of("UNKNOWN","CLOSED")) {
            update.accept(state);
            assertThat(request(first, "/api/v1/jobs/" + id, null).statusCode()).isEqualTo(404);
            assertThat(request(first, APPS, null).body()).contains(id);
            assertThat(request(second, APPS, null).body()).doesNotContain(id);
        }
    }

    private static final String NOTICES = "/api/v1/me/notifications";

    private int preference(HttpClient client, String suffix, String csrf, String body) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + NOTICES + suffix))
                .header("Content-Type","application/json").PUT(HttpRequest.BodyPublishers.ofString(body));
        if (csrf != null) builder.header("X-CSRF-TOKEN",csrf);
        return client.send(builder.build(), HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    @Test void onlyNewVerifiedJobsNotifyOptedInAccountsOnce() throws Exception {
        var first = browser();
        var second = browser();
        assertThat(request(first, NOTICES, null).statusCode()).isEqualTo(401);
        login(first, UUID.randomUUID().toString(), true);
        login(second, UUID.randomUUID().toString(), true);
        var token = field(first,"/api/v1/session","csrfToken");
        var token2 = field(second,"/api/v1/session","csrfToken");
        String enable = "{\"enabled\":true}";
        assertThat(preference(first,"/preferences",null,enable)).isEqualTo(403);
        assertThat(preference(first,"/preferences",token,enable)).isEqualTo(204);
        String baseline = field(first,NOTICES,"baseline");
        assertThat(preference(first,"/preferences",token,enable)).isEqualTo(204);
        assertThat(field(first,NOTICES,"baseline")).isEqualTo(baseline);
        ingestion.ingest("DEMO_JSON");
        long id = System.currentTimeMillis();
        var published = Instant.now();
        java.util.function.BiConsumer<Long,Instant> sync = (key,date) -> {
            var job = new com.careerradar.catalog.JobNormalizer().normalizeSearchResult(
                    new com.careerradar.catalog.IncomingJob(key.toString(),"Offline test","Example",null,null,
                        com.careerradar.catalog.WorkMode.REMOTE,java.util.List.of(),null,date,null));
            var row = new com.careerradar.catalog.JobicyCatalog.Record(job, "https://jobicy.com/jobs/"+key+"-fixture",
                    "Anywhere","Offline fixture","junior","full-time","WORLDWIDE","ACTIVE");
            live.synchronize(java.util.List.of(row),Map.of(key,"ACTIVE"),Instant.now());
        };
        sync.accept(id-1,published.minusSeconds(3600));
        assertThat(JSON.readTree(request(first,NOTICES,null).body()).get("unread").asInt()).isZero();
        sync.accept(id,published);
        sync.accept(id,published);
        var inbox = JSON.readTree(request(first,NOTICES,null).body());
        assertThat(inbox.get("unread").asInt()).isOne();
        assertThat(inbox.get("items").size()).isOne();
        assertThat(request(first,NOTICES+"/unread",null).body()).isEqualTo("1");
        assertThat(request(second,NOTICES+"/unread",null).body()).isEqualTo("0");
        String item = inbox.at("/items/0/id").asString();
        assertThat(request(second,NOTICES,null).body()).doesNotContain(item);
        assertThat(preference(second,"/"+item+"/read",token2,"{}")).isEqualTo(404);
        assertThat(preference(first,"/"+item+"/read",token,"{}")).isEqualTo(204);
        assertThat(preference(first,"/"+item+"/read",token,"{}")).isEqualTo(204);
        assertThat(preference(first,"/preferences",token,"{\"enabled\":false}")).isEqualTo(204);
        sync.accept(id+1,Instant.now());
        live.synchronize(java.util.List.of(),Map.of(id,"CLOSED"),Instant.now());
        var after = JSON.readTree(request(first,NOTICES,null).body());
        assertThat(after.get("unread").asInt()).isZero();
        assertThat(after.get("items").size()).isOne();
        assertThat(after.at("/items/0/availability").asString()).isEqualTo("CLOSED");
    }
    @Test void recruitmentDatesAndPrivateReminderLifecycle() throws Exception {
        var first = browser();
        var second = browser();
        login(first, UUID.randomUUID().toString(), true);
        login(second, UUID.randomUUID().toString(), true);
        String token = field(first,"/api/v1/session","csrfToken");
        String other = field(second,"/api/v1/session","csrfToken");
        var handler = HttpResponse.BodyHandlers.ofString();
        var today = java.time.LocalDate.now(java.time.ZoneId.of("Europe/Istanbul"));
        String body = """
            {"company":"Fixture","position":"Test","status":"PLANNED","deadline":"%s","interviewOn":"%s",
             "recruitment":{"category":"PUBLIC","quota":2,"opensOn":"%s","deadlineTime":"15:30",
              "applicationUrl":"https://example.org/apply","examOn":"%s","minimumScore":72.5,"codes":"4531",
              "remindWeek":true,"remindThree":true,"remindOne":true}}
            """.formatted(today.plusDays(7),today.plusDays(1),today,today.plusDays(3));
        for (String invalid : java.util.List.of(body.replace("15:30","24:00"),body.replace("72.5","101"),
                body.replace("https:","http:"),body.replace("PUBLIC","OTHER"),
                body.replace(today.toString(), today.plusDays(8).toString()))) {
            assertThat(first.send(tracking("POST","",token,invalid),handler).statusCode()).isEqualTo(400);
        }
        var created = first.send(tracking("POST","",token,body),handler);
        assertThat(created.statusCode()).isEqualTo(201);
        String id = JSON.readTree(created.body()).get("id").asString();
        assertThat(request(first, APPS+"/"+id,null).body()).contains("4531","15:30","72.5");
        assertThat(request(second, APPS+"/"+id,null).statusCode()).isEqualTo(404);
        var inbox = JSON.readTree(request(first,NOTICES,null).body());
        assertThat(inbox.get("unread").asInt()).isEqualTo(3);
        assertThat(inbox.toString()).contains("EXAM","DEADLINE","INTERVIEW").doesNotContain("4531");
        String read = "/"+inbox.get("items").get(0).get("id").asString()+"/read";
        assertThat(preference(second,read,other,"{}")).isEqualTo(404);
        assertThat(preference(first,read,null,"{}")).isEqualTo(403);
        assertThat(preference(first,read,token,"{}")).isEqualTo(204);
        assertThat(request(second, NOTICES+"/unread",null).body()).isEqualTo("0");
        String edit = body.replaceFirst("[{]", "{\"version\":0,");
        assertThat(first.send(tracking("PUT","/"+id,token,edit),handler).statusCode()).isEqualTo(200);
        assertThat(request(first, NOTICES+"/unread",null).body()).isEqualTo("2");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM application_reminders WHERE application_id=?",
                Integer.class,UUID.fromString(id))).isEqualTo(6);
        assertThat(first.send(tracking("PATCH","/"+id+"/status",token,
                "{\"version\":1,\"status\":\"WITHDRAWN\"}"),handler).statusCode()).isEqualTo(200);
        assertThat(request(first, NOTICES+"/unread",null).body()).isEqualTo("0");
    }
    @Test void editingDeadlineReplansOnlyFutureRemindersAndAllowsClearingUnknowns() throws Exception {
        var client = browser();
        login(client,UUID.randomUUID().toString(),true);
        String token = field(client,"/api/v1/session","csrfToken");
        var handler = HttpResponse.BodyHandlers.ofString();
        var tomorrow = java.time.LocalDate.now(java.time.ZoneId.of("Europe/Istanbul")).plusDays(1);
        String plan = """
            {"company":"Fixture","position":"Engineer","status":"PLANNED","deadline":"%s",
             "recruitment":{"remindOne":true,"deadlineTime":"11:15"}}
            """.formatted(tomorrow);
        var created = client.send(tracking("POST","",token,plan),handler);
        var id = JSON.readTree(created.body()).get("id").asString();
        assertThat(request(client, NOTICES+"/unread",null).body()).isEqualTo("1");
        String later = plan.replace(tomorrow.toString(),tomorrow.plusDays(4).toString())
                .replaceFirst("[{]", "{\"version\":0,");
        assertThat(client.send(tracking("PUT","/"+id,token,later),handler).statusCode()).isEqualTo(200);
        assertThat(request(client, NOTICES+"/unread",null).body()).isEqualTo("0");
        assertThat(jdbc.queryForObject("""
                SELECT (due_at AT TIME ZONE 'Europe/Istanbul')::time = time '00:00'
                FROM application_reminders WHERE application_id=?
                """,Boolean.class,UUID.fromString(id))).isTrue();
        String clear = PLAN.replace("}",",\"version\":1,\"recruitment\":{}}");
        var saved = client.send(tracking("PUT","/"+id,token,clear),handler);
        assertThat(saved.statusCode()).isEqualTo(200);
        assertThat(JSON.readTree(saved.body()).get("recruitment").get("deadlineTime").isNull()).isTrue();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM application_reminders WHERE application_id=?",
                Integer.class,UUID.fromString(id))).isZero();
    }
    @Test void matchesAreScopedAndUncertainResultsRemainVisible() throws Exception {
        String path = "/api/v1/me/matches";
        var a = browser();
        var b = browser();
        assertThat(request(a,path,null).statusCode()).isEqualTo(401);
        login(a,UUID.randomUUID().toString(),true);
        login(b,UUID.randomUUID().toString(),true);
        var token = field(a,"/api/v1/session","csrfToken");
        String profile = """
                {"kpssType":"P3","kpssScore":"75,50","kpssYear":"2024","qualificationCodes":["4531"],
                "degree":"Bilgisayar Mühendisliği","languageExams":["Synthetic Exam"],"skills":["Java"]}
                """;
        assertThat(put(a,token,profile.replace("75,50","101")).statusCode()).isEqualTo(400);
        assertThat(put(a,token,profile).statusCode()).isEqualTo(200);
        assertThat(request(b,PROFILE,null).body()).doesNotContain("Synthetic Exam");
        String manual = """
            {"company":"Fixture54","position":"Java Developer","status":"PLANNED","notes":"private note",
             "recruitment":{"category":"PUBLIC","codes":"4531","kpssType":"P3","kpssYear":2024,"minimumScore":75.5}}
            """;
        var handler = HttpResponse.BodyHandlers.ofString();
        assertThat(a.send(tracking("POST","",token,manual),handler).statusCode()).isEqualTo(201);
        assertThat(a.send(tracking("POST","",token,PLAN.replace("Synthetic","Uncertain54")),handler).statusCode()).isEqualTo(201);
        assertThat(a.send(tracking("POST","",token,PLAN.replace("}",",\"demo\":true}")),handler).statusCode()).isEqualTo(201);
        var matches = request(a,path,null);
        assertThat(matches.statusCode()).isEqualTo(200);
        assertThat(matches.body()).contains("MANUAL","Fixture54","DEMO","Uncertain54","tabanı karşılanıyor")
                .doesNotContain("private note","Synthetic Exam");
        assertThat(request(b,path,null).body()).doesNotContain("Fixture54","Uncertain54");
    }

    @Test void optionalRelevantNotificationsUseEachProfileWithoutMovingBaseline() throws Exception {
        var a = browser();
        var b = browser();
        login(a,UUID.randomUUID().toString(),true);
        login(b,UUID.randomUUID().toString(),true);
        for (var user : java.util.List.of(a,b)) {
            var token = field(user,"/api/v1/session","csrfToken");
            assertThat(put(user,token,user==a?"{\"skills\":[\"Node.js\"]}":"{\"skills\":[\"Rust\"]}").statusCode()).isEqualTo(200);
            assertThat(preference(user,"/preferences",token,"{\"enabled\":true}")).isEqualTo(204);
            var before = field(user,NOTICES,"baseline");
            assertThat(preference(user,"/preferences",token,"{\"enabled\":true,\"relevantOnly\":true}")).isEqualTo(204);
            assertThat(field(user,NOTICES,"baseline")).isEqualTo(before);
        }
        String key = Long.toString(System.currentTimeMillis());
        var job = new com.careerradar.catalog.JobNormalizer().normalizeSearchResult(
                new com.careerradar.catalog.IncomingJob(key,"NodeJS Developer","Example",null,null,
                com.careerradar.catalog.WorkMode.REMOTE,java.util.List.of(),null,Instant.now(),null));
        var row = new com.careerradar.catalog.JobicyCatalog.Record(job,"https://jobicy.com/jobs/"+key+"-fixture",
                "Europe","Offline fixture","junior","full-time","UNCONFIRMED","ACTIVE");
        for (int i=0;i<2;i++) live.synchronize(java.util.List.of(row),Map.of(Long.valueOf(key),"ACTIVE"),Instant.now());
        assertThat(request(a,NOTICES+"/unread",null).body()).isEqualTo("1");
        assertThat(request(b,NOTICES+"/unread",null).body()).isEqualTo("0");
        assertThat(request(b,"/api/v1/me/matches",null).body()).contains("NodeJS Developer","Türkiye’den");
    }
}
