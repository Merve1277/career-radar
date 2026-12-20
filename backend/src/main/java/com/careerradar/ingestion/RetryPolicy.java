package com.careerradar.ingestion;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.stereotype.Component;

@Component
class RetryPolicy {
    private final IngestionSettings settings;

    RetryPolicy(IngestionSettings settings) {
        this.settings = settings;
    }

    boolean canRetry(IngestionError error, int retriesAlreadyUsed) {
        return retriesAlreadyUsed < settings.maxRetries()
                && (error == IngestionError.TIMEOUT || error == IngestionError.NETWORK_FAILURE
                    || error == IngestionError.UPSTREAM_UNAVAILABLE);
    }

    Duration delay(int retriesAlreadyUsed) {
        long ceiling = settings.maxBackoff().toMillis();
        long exponential = Math.min(ceiling, settings.baseBackoff().toMillis() * (1L << retriesAlreadyUsed));
        long jitter = ThreadLocalRandom.current().nextLong(Math.min(exponential / 2, ceiling - exponential) + 1);
        return Duration.ofMillis(exponential + jitter);
    }
}
