package com.careerradar.ingestion;

import java.time.Clock;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class IngestionConfiguration {
    @Bean
    Clock ingestionClock() {
        return Clock.systemUTC();
    }

    @Bean
    IngestionSettings ingestionSettings(
            @Value("${careerradar.ingestion.lease-duration:PT60S}") Duration leaseDuration,
            @Value("${careerradar.ingestion.max-retries:2}") int maxRetries,
            @Value("${careerradar.ingestion.base-backoff:PT0.25S}") Duration baseBackoff,
            @Value("${careerradar.ingestion.max-backoff:PT10S}") Duration maxBackoff,
            @Value("${careerradar.ingestion.daily-attempt-budget:1000}") int dailyAttemptBudget) {
        return new IngestionSettings(leaseDuration, maxRetries, baseBackoff, maxBackoff, dailyAttemptBudget);
    }

    @Bean
    RetrySleeper retrySleeper() {
        return delay -> Thread.sleep(delay.toMillis(), delay.toNanosPart() % 1_000_000);
    }

    @Bean
    JobSourceAdapter syntheticJsonBoard() {
        return new SyntheticJobSourceAdapter("DEMO_JSON", SyntheticFixtures.board("json", 0));
    }

    @Bean
    JobSourceAdapter syntheticFeedBoard() {
        return new SyntheticJobSourceAdapter("DEMO_FEED", SyntheticFixtures.board("feed", 7));
    }

    @Bean
    @ConditionalOnProperty(name = "careerradar.ingestion.demo-run", havingValue = "true")
    ApplicationRunner syntheticIngestionRunner(IngestionService ingestion) {
        return arguments -> {
            for (String source : java.util.List.of("DEMO_JSON", "DEMO_FEED")) {
                try {
                    ingestion.ingest(source);
                } catch (IngestionException unavailable) {
                    if (unavailable.code() != IngestionError.ALREADY_RUNNING) throw unavailable;
                }
            }
        };
    }
}
