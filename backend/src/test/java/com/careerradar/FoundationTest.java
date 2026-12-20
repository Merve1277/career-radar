package com.careerradar;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FoundationTest {
    @LocalServerPort
    private int port;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void migrationIsAppliedOnce() {
        assertThat(jdbc.queryForObject(
                "SELECT value FROM foundation_metadata WHERE name = 'schema_version'", String.class))
                .isEqualTo("1");
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM flyway_schema_history WHERE version = '1' AND success = true",
                Integer.class)).isEqualTo(1);
    }

    @Test
    void readinessReturnsUpWithoutInternalDetails() throws Exception {
        var request = HttpRequest.newBuilder(URI.create(
                "http://localhost:" + port + "/actuator/health/readiness")).GET().build();
        var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("{\"status\":\"UP\"}");
    }

    @Test
    void defaultProfileHasSecureCookiesAndNoLoginProvider() throws Exception {
        var client = HttpClient.newHttpClient();
        String base = "http://localhost:" + port + "/api/v1/";
        var response = client.send(HttpRequest.newBuilder(URI.create(base + "session")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("set-cookie").orElseThrow()
                .matches(".*Secure.*HttpOnly.*SameSite=Lax.*")).isTrue();
        var data = new tools.jackson.databind.json.JsonMapper().readTree(response.body());
        assertThat(data.get("authenticated").asBoolean()).isFalse();
        assertThat(data.get("loginAvailable").asBoolean()).isFalse();
        assertThat(client.send(HttpRequest.newBuilder(URI.create(base + "auth/login")).build(),
                HttpResponse.BodyHandlers.discarding()).statusCode()).isEqualTo(503);
    }
}
