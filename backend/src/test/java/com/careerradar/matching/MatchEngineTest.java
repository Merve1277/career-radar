package com.careerradar.matching;

import com.careerradar.profile.CareerProfile;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class MatchEngineTest {
    private final MatchEngine engine = new MatchEngine();
    private CareerProfile profile(String score,String year) {
        return new CareerProfile("","","","BACHELOR","JUNIOR",List.of("JS","Node.js","Postgres","K8s"),
                List.of("yazılım mühendisi"),List.of("35"),List.of("bankacılık"),List.of("FULL_TIME"),
                List.of("REMOTE"),"Bilgisayar Mühendisliği","KPSS P3",year,score,List.of(),List.of("4531"));
    }
    private Opportunity vacancy(Opportunity.Rules rules) {
        return new Opportunity(UUID.randomUUID(),"MANUAL","YAZILIM MÜHENDİSİ","Fixture","İZMİR","REMOTE",
                "senior","Tam zamanlı","BANK",List.of(),"JavaScript NodeJS PostgreSQL Kubernetes Python",null,rules);
    }

    @Test void aliasesAreTokenBoundedAndPreferencesAreNotRequirements() {
        var r = engine.evaluate(profile("",""),vacancy(null));
        assertThat(r.matching()).containsExactlyInAnyOrder("JavaScript","Node.js","PostgreSQL","Kubernetes");
        assertThat(r.missing()).containsExactly("Python");
        assertThat(r.preferences()).hasSize(5);
        assertThat(r.differences()).anyMatch(t -> t.startsWith("Deneyim"));
        assertThat(r.failed()).isEmpty();
        assertThat(MatchEngine.fold("IĞDIR")).isEqualTo(MatchEngine.fold("ığdır"));
    }

    @Test void thresholdIsInclusiveAndRequiresComparableExam() {
        var job = vacancy(new Opportunity.Rules("Lisans","Bilgisayar Mühendisliği","4531","P3",2024,
                new BigDecimal("75.00001"),true));
        var pass = engine.evaluate(profile("75.00001","2024"),job);
        assertThat(pass.satisfied()).hasSize(6);
        assertThat(pass.verify()).isNotEmpty();
        assertThat(engine.evaluate(profile("75","2024"),job).failed()).hasSize(1);
        for (var p : List.of(profile("","2024"),profile("52","2023"))) {
            var unknown = engine.evaluate(p,job);
            assertThat(unknown.failed()).isEmpty();
            assertThat(unknown.satisfied()).noneMatch(v -> v.contains("taban"));
            assertThat(unknown.verify()).anyMatch(v -> v.contains("taban"));
        }
    }

    @Test void absentRequirementsCannotPassOrFail() {
        var result = engine.evaluate(profile("100","2024"),vacancy(null));
        assertThat(result.failed()).isEmpty();
        assertThat(result.satisfied()).isEmpty();
        assertThat(result.verify()).isNotEmpty();
    }
}
