package com.careerradar.catalog;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record JobSource(UUID id, String code, String name, SourceKind kind,
                        String officialUrl, SourceStatus status, boolean demo,
                        boolean enabled, String permissionRef, LocalDate researchedAt, LocalDate reviewAt,
                        Instant lastSuccessAt, boolean scheduledEnabled, int intervalMinutes) {
    public boolean localJobicyAllowed() {
        return "JOBICY".equals(code) && !demo && kind == SourceKind.JOB_API && status == SourceStatus.VERIFIED
                && "jobicy-local-review".equals(permissionRef);
    }

    public boolean scheduledIngestionAllowed() {
        return scheduledEnabled && syntheticIngestionAllowed();
    }

    public boolean syntheticIngestionAllowed() {
        return demo && kind == SourceKind.SYNTHETIC && enabled
                && status == SourceStatus.VERIFIED
                && "internal-synthetic-fixture".equals(permissionRef);
    }
}
