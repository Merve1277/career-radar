package com.careerradar.catalog;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JobNormalizerTest {
    private final JobNormalizer normalizer = new JobNormalizer();

    @Test
    void normalizesUnicodeAndTurkishCaseWithoutChangingVisibleMeaning() {
        var normalized = normalizer.normalize(job("  İSTANBUL   Java  ", "IŞIK\u00a0Yazılım", null,
                "35", List.of("JAVA", "java", "JavaScript", " SQL ")));
        assertThat(normalized.title()).isEqualTo("İSTANBUL Java");
        assertThat(normalized.normalizedTitle()).isEqualTo("istanbul java");
        assertThat(normalized.normalizedCompany()).isEqualTo("ışık yazılım");
        assertThat(normalized.skills()).containsExactly("java", "javascript", "sql");
    }

    @Test
    void removesOnlyKnownTrackingParameters() {
        var first = normalizer.normalize(job("Demo — Java", "Demo Studio",
                "https://DEMO.invalid/jobs/one?id=4&utm_source=test", null, null));
        var second = normalizer.normalize(job("Demo — New title", "demo studio",
                "https://demo.invalid/jobs/one?id=4", null, null));
        var different = normalizer.normalize(job("Demo — Java", "Demo Studio",
                "https://demo.invalid/jobs/one?id=5", null, null));
        assertThat(first.dedupKey()).isEqualTo(second.dedupKey()).isNotEqualTo(different.dedupKey());
    }

    @Test
    void keepsDifferentCompaniesSeparate() {
        var first = normalizer.normalize(job("Demo — Java", "Demo Studio",
                "https://demo.invalid/jobs/one", null, null));
        var second = normalizer.normalize(job("Demo — Java", "Other Demo Studio",
                "https://demo.invalid/jobs/one", null, null));
        assertThat(first.dedupKey()).isNotEqualTo(second.dedupKey());
    }

    @Test
    void doesNotDeduplicateGenericLinksOrFragments() {
        assertThat(normalizer.normalize(job("Demo — Java", "Demo Studio",
                "https://demo.invalid/careers", null, null)).dedupKey()).isNull();
        assertThat(normalizer.normalize(job("Demo — Java", "Demo Studio",
                "https://demo.invalid/jobs/one#another", null, null)).dedupKey()).isNull();
    }

    @Test
    void rejectsNonDemoAndCredentialBearingUrls() {
        assertThatThrownBy(() -> normalizer.normalize(job("Demo — Java", "Demo Studio",
                "https://example.com/jobs/one", null, null))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> normalizer.normalize(job("Demo — Java", "Demo Studio",
                "https://user@demo.invalid/jobs/one", null, null))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsInvalidCityAndMarkup() {
        assertThatThrownBy(() -> normalizer.normalize(job("Demo — Java", "Demo Studio", null,
                "99", null))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> normalizer.normalize(job("<b>Demo</b>", "Demo Studio", null,
                null, null))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void preservesOpaqueExternalIdAndNullableFields() {
        var normalized = normalizer.normalize(job("Demo — Java", "Demo Studio", null, null, null));
        assertThat(normalized.externalId()).isEqualTo("Case-Sensitive-ID");
        assertThat(normalized.cityCode()).isNull();
        assertThat(normalized.postedAt()).isNull();
        assertThat(normalized.skills()).isEmpty();
    }

    @Test
    void rejectsReversedDates() {
        var raw = new IncomingJob("one", "Demo — Java", "Demo Studio", null, null, null, List.of(),
                null, Instant.parse("2026-12-02T00:00:00Z"), Instant.parse("2026-12-01T00:00:00Z"));
        assertThatThrownBy(() -> normalizer.normalize(raw)).isInstanceOf(IllegalArgumentException.class);
    }

    private IncomingJob job(String title, String company, String url, String city, List<String> skills) {
        return new IncomingJob("Case-Sensitive-ID", title, company, city, JobLevel.INTERN,
                WorkMode.HYBRID, skills, url, null, null);
    }
}
