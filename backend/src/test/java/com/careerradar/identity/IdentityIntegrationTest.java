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
}
