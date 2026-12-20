package com.careerradar.ingestion.jooble;

import java.time.Clock;

import com.careerradar.catalog.JobNormalizer;
import com.careerradar.catalog.SourceRegistry;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "careerradar.jooble.enabled", havingValue = "true")
class JoobleConfiguration {
    @Bean
    JoobleSearchAdapter joobleSearchAdapter(SourceRegistry registry, JobNormalizer normalizer,
                                           JoobleQuota quota, Clock clock) {
        return new JoobleSearchAdapter(registry, normalizer, JoobleHttpClient.production(clock),
                quota, () -> System.getenv("JOOBLE_API_KEY"), clock);
    }
}
