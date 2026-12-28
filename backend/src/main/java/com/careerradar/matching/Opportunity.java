package com.careerradar.matching;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record Opportunity(UUID id, String source, String title, String company, String city, String mode,
                          String level, String employment, String industry, List<String> skills,
                          String mentions, String geography, Rules rules) {
    public record Rules(String education, String degrees, String codes, String scoreType,
                        Integer year, BigDecimal minimum, boolean additional) {}
}
