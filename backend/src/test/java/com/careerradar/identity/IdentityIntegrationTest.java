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
        jdbc.update("DELETE FROM accounts WHERE id = ?", id);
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
        var jobs = JSON.readTree(request(first, "/api/v1/jobs", null).body()).get("items");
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
}
