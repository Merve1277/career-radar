package com.careerradar.ingestion;

import com.careerradar.catalog.SourceRegistry;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnExpression("${careerradar.ingestion.scheduler.enabled:false} or ${careerradar.jobicy.enabled:false}")
class IngestionSchedulerConfiguration {
    @Bean
    IngestionScheduler ingestionScheduler(SourceRegistry sources, IngestionService ingestion,
                                          IngestionLeaseService leases, JobicyMonitor monitor,
                                          @Value("${careerradar.ingestion.scheduler.enabled:false}") boolean demos) {
        return new IngestionScheduler(sources, ingestion, leases, monitor, demos);
    }
}
