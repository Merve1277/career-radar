package com.careerradar.catalog;

import java.util.List;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
class LocalCatalog {
    final boolean enabled;
    private final boolean demoVisible;
    private final SourceRegistry registry;

    LocalCatalog(Environment env, SourceRegistry registry) {
        enabled = env.matchesProfiles("local-live") && "127.0.0.1".equals(env.getProperty("server.address"));
        this.registry = registry;
        demoVisible = !env.matchesProfiles("beta");
    }

    boolean permits(JobSource source) {
        return (demoVisible && VisibleJobs.permits(source)) || (enabled && source.localJobicyAllowed());
    }

    List<String> allowed() {
        return registry.findAll().stream().filter(this::permits).map(JobSource::code).toList();
    }
}
