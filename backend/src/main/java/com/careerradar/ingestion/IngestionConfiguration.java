package com.careerradar.ingestion;

import java.time.Clock;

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
            ingestion.ingest("DEMO_JSON");
            ingestion.ingest("DEMO_FEED");
        };
    }
}
