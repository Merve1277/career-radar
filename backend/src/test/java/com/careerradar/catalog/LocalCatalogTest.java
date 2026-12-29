package com.careerradar.catalog;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class LocalCatalogTest {
    private static JobSource demo() {
        return new JobSource(UUID.randomUUID(), "DEMO_JSON", "Demo", SourceKind.SYNTHETIC,
                "https://example.invalid", SourceStatus.VERIFIED, true, true,
                "internal-synthetic-fixture", LocalDate.of(2026, 1, 1), null,
                null, false, 0);
    }

    @Test
    void betaProfileDoesNotExposeSyntheticCatalog() {
        var betaEnvironment = new MockEnvironment();
        betaEnvironment.setActiveProfiles("beta");
        var beta = new LocalCatalog(betaEnvironment, null);
        var development = new LocalCatalog(new MockEnvironment(), null);

        assertFalse(beta.permits(demo()));
        assertTrue(development.permits(demo()));
    }
}
