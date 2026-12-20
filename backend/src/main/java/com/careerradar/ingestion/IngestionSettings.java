package com.careerradar.ingestion;

import java.time.Duration;

record IngestionSettings(Duration leaseDuration, int maxRetries, Duration baseBackoff,
                         Duration maxBackoff, int dailyAttemptBudget) {
    IngestionSettings {
        if (leaseDuration.compareTo(Duration.ofSeconds(2)) < 0
                || leaseDuration.compareTo(Duration.ofMinutes(15)) > 0
                || maxRetries < 0 || maxRetries > 3
                || baseBackoff.toMillis() < 1 || maxBackoff.compareTo(baseBackoff) < 0
                || maxBackoff.compareTo(Duration.ofMinutes(1)) > 0
                || leaseDuration.compareTo(maxBackoff.plusSeconds(1)) <= 0
                || dailyAttemptBudget < 1 || dailyAttemptBudget > 10000) {
            throw new IllegalArgumentException("INVALID_INGESTION_SETTINGS");
        }
    }
}
