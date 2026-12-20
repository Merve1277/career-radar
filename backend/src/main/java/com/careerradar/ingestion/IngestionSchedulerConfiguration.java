package com.careerradar.ingestion;

import com.careerradar.catalog.SourceRegistry;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "careerradar.ingestion.scheduler.enabled", havingValue = "true")
class IngestionSchedulerConfiguration {
    @Bean
    IngestionScheduler ingestionScheduler(SourceRegistry sources, IngestionService ingestion,
                                          IngestionLeaseService leases) {
        return new IngestionScheduler(sources, ingestion, leases);
    }
}
