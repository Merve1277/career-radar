package com.careerradar.ingestion;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SyntheticJobSourceAdapterTest {
    private final SyntheticJobSourceAdapter adapter =
            new SyntheticJobSourceAdapter("DEMO_JSON", SyntheticFixtures.board("json", 0));

    @Test
    void paginatesWithoutLosingRecords() {
        JobPage first = adapter.fetch(null, 6);
        assertThat(first.records()).hasSize(6);
        assertThat(first.complete()).isFalse();
        JobPage last = adapter.fetch(first.nextCursor(), 6);
        assertThat(last.records()).hasSize(4);
        assertThat(last.complete()).isTrue();
        assertThat(last.nextCursor()).isNull();
    }

    @Test
    void fixturesAreClearlyLabeledAndUseFictionalUrls() {
        assertThat(adapter.fetch(null, 100).records()).allSatisfy(job -> {
            assertThat(job.title()).startsWith("Demo —");
            assertThat(job.company()).startsWith("Demo Fictional");
            assertThat(job.deduplicationUrl()).contains(".invalid/");
        });
    }

    @Test
    void refusesInvalidLimitsAndCursors() {
        assertThatThrownBy(() -> adapter.fetch(null, 0)).isInstanceOf(IngestionException.class);
        assertThatThrownBy(() -> adapter.fetch("-1", 10)).isInstanceOf(IngestionException.class);
        assertThatThrownBy(() -> adapter.fetch("no", 10)).isInstanceOf(IngestionException.class);
    }
}
