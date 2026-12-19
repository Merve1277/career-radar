package com.careerradar.ingestion.jooble;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import com.careerradar.catalog.SourceRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

@SpringBootTest(properties = {
        "spring.flyway.default-schema=jooble_integration",
        "spring.flyway.schemas=jooble_integration",
        "spring.datasource.hikari.connection-init-sql=SET search_path TO jooble_integration",
        "careerradar.jooble.enabled=false"
})
class JoobleQuotaIntegrationTest {
    private static final Instant NOW = Instant.parse("2026-12-20T10:00:00Z");
    @Autowired private JoobleQuota quota;
    @Autowired private SourceRegistry sources;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ApplicationContext context;
    private UUID sourceId;

    @BeforeEach
    void resetState() {
        sourceId = sources.findByCode("JOOBLE_TR").orElseThrow().id();
        jdbc.update("DELETE FROM jooble_request_state WHERE source_id = ?", sourceId);
    }

    @Test
    void liveAdapterIsDisabledByDefaultAndRegistryRemainsClosed() {
        assertThat(context.getBeansOfType(JoobleSearchAdapter.class)).isEmpty();
        assertThat(sources.findByCode("JOOBLE_TR").orElseThrow().enabled()).isFalse();
    }

    @Test
    void persistsBudgetAndResetsAtUtcMidnight() {
        for (int i = 0; i < 80; i++) quota.reserve(sourceId, NOW);
        var failure = catchThrowableOfType(() -> quota.reserve(sourceId, NOW), JoobleException.class);
        assertThat(failure.code()).isEqualTo(JoobleError.RATE_LIMITED);
        assertThat(failure.retryAt()).isEqualTo(Instant.parse("2026-12-21T00:00:00Z"));
        assertThat(count()).isEqualTo(80);
        quota.reserve(sourceId, Instant.parse("2026-12-21T00:00:00Z"));
        assertThat(count()).isEqualTo(1);
    }

    @Test
    void honorsCooldownAcrossUtcDayBoundary() {
        quota.reserve(sourceId, NOW);
        Instant retryAt = Instant.parse("2026-12-21T14:00:00Z");
        quota.rateLimited(sourceId, retryAt);
        quota.rateLimited(sourceId, Instant.parse("2026-12-21T00:00:00Z"));
        var failure = catchThrowableOfType(() -> quota.reserve(sourceId,
                Instant.parse("2026-12-21T09:00:00Z")), JoobleException.class);
        assertThat(failure.code()).isEqualTo(JoobleError.RATE_LIMITED);
        assertThat(failure.retryAt()).isEqualTo(retryAt);
        quota.reserve(sourceId, retryAt);
        assertThat(count()).isEqualTo(1);
    }

    @Test
    void accessDenialRemainsBlockedAfterMidnight() {
        quota.reserve(sourceId, NOW);
        quota.accessDenied(sourceId);
        assertThatThrownBy(() -> quota.reserve(sourceId, NOW.plusSeconds(86400)))
                .isInstanceOf(JoobleException.class).extracting("code").isEqualTo(JoobleError.ACCESS_DENIED);
        assertThat(count()).isEqualTo(1);
    }

    @Test
    void concurrentReservationsCannotExceedLimit() throws Exception {
        for (int i = 0; i < 79; i++) quota.reserve(sourceId, NOW);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var first = executor.submit(this::tryReserve);
            var second = executor.submit(this::tryReserve);
            assertThat(first.get(5, TimeUnit.SECONDS) + second.get(5, TimeUnit.SECONDS)).isEqualTo(1);
            assertThat(count()).isEqualTo(80);
        } finally {
            executor.shutdownNow();
        }
    }

    private int tryReserve() {
        try {
            quota.reserve(sourceId, NOW);
            return 1;
        } catch (JoobleException blocked) {
            assertThat(blocked.code()).isEqualTo(JoobleError.RATE_LIMITED);
            return 0;
        }
    }

    private int count() {
        return jdbc.queryForObject("SELECT request_count FROM jooble_request_state WHERE source_id = ?",
                Integer.class, sourceId);
    }
}
