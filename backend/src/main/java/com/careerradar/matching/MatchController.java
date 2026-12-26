package com.careerradar.matching;

import com.careerradar.catalog.CatalogCandidates;
import com.careerradar.profile.ProfileReader;
import com.careerradar.tracking.PersonalCandidates;
import java.util.*;
import java.util.stream.Stream;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@Controller
class MatchController {
    private final CatalogCandidates catalog;
    private final PersonalCandidates personal;
    private final ProfileReader profiles;
    private final MatchEngine engine;

    MatchController(CatalogCandidates catalog, PersonalCandidates personal, ProfileReader profiles, MatchEngine engine) {
        this.catalog=catalog;
        this.personal=personal;
        this.profiles=profiles;
        this.engine=engine;
    }

    @GetMapping("/matches")
    String page() { return "forward:/index.html"; }

    @GetMapping("/api/v1/me/matches")
    @ResponseBody
    @Transactional(readOnly=true, isolation=Isolation.REPEATABLE_READ)
    public List<MatchEngine.Result> matches(@AuthenticationPrincipal UUID account) {
        var profile = profiles.read(account);
        return Stream.concat(catalog.visible(null).stream(),personal.planned(account).stream())
                .map(job -> engine.evaluate(profile,job))
                .sorted(Comparator.comparing((MatchEngine.Result r) -> !r.failed().isEmpty())
                    .thenComparing(r -> !r.relevant())
                    .thenComparingInt(r -> -r.matching().size())
                    .thenComparingInt(r -> -r.preferences().size()))
                .toList();
    }
}
