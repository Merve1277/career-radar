package com.careerradar.ingestion;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RetryPolicyTest {
    private final IngestionSettings settings =
            new IngestionSettings(Duration.ofSeconds(30), 2, Duration.ofMillis(250),
                    Duration.ofMillis(600), 100);
    private final RetryPolicy policy = new RetryPolicy(settings);

    @Test
    void exponentialBackoffWithJitterIsBounded() {
        for (int i = 0; i < 20; i++) {
            assertThat(policy.delay(0).toMillis()).isBetween(250L, 375L);
            assertThat(policy.delay(1).toMillis()).isBetween(500L, 600L);
        }
    }

    @Test
    void retriesOnlyKnownTransientFailuresWithinLimit() {
        for (var error : new IngestionError[]{IngestionError.TIMEOUT, IngestionError.NETWORK_FAILURE,
                IngestionError.UPSTREAM_UNAVAILABLE}) {
            assertThat(policy.canRetry(error, 0)).isTrue();
            assertThat(policy.canRetry(error, 1)).isTrue();
            assertThat(policy.canRetry(error, 2)).isFalse();
        }
        for (var error : new IngestionError[]{IngestionError.ACCESS_DENIED, IngestionError.RATE_LIMITED,
                IngestionError.QUOTA_EXHAUSTED, IngestionError.INVALID_RECORD,
                IngestionError.LEASE_LOST, IngestionError.FETCH_FAILED}) {
            assertThat(policy.canRetry(error, 0)).isFalse();
        }
    }

    @Test
    void configurationRejectsDelayLongerThanLease() {
        assertThatThrownBy(() -> new IngestionSettings(Duration.ofSeconds(2), 2,
                Duration.ofSeconds(1), Duration.ofSeconds(2), 10))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
