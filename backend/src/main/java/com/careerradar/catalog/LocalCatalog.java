package com.careerradar.catalog;

import java.util.List;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
class LocalCatalog {
    final boolean enabled;
    private final SourceRegistry registry;

    LocalCatalog(Environment env, SourceRegistry registry) {
        enabled = env.matchesProfiles("local-live") && "127.0.0.1".equals(env.getProperty("server.address"));
        this.registry = registry;
    }

    boolean permits(JobSource source) {
        return VisibleJobs.permits(source) || (enabled && "JOBICY".equals(source.code())
                && !source.demo() && source.kind() == SourceKind.JOB_API && source.status() == SourceStatus.VERIFIED
                && "jobicy-local-review".equals(source.permissionRef()));
    }

    List<String> allowed() {
        return registry.findAll().stream().filter(this::permits).map(JobSource::code).toList();
    }
}
