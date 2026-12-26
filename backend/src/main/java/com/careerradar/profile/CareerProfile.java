package com.careerradar.profile;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.UnaryOperator;

import com.careerradar.catalog.EmploymentType;
import com.careerradar.catalog.JobLevel;
import com.careerradar.catalog.JobNormalizer;
import com.careerradar.catalog.WorkMode;
import tools.jackson.databind.JsonNode;

public record CareerProfile(String displayName, String title, String summary, String education, String experience,
                     List<String> skills, List<String> roles, List<String> cities, List<String> industries,
                     List<String> employmentTypes, List<String> workModes, String degree,
                     String kpssType, String kpssYear, String kpssScore, List<String> languageExams,
                     List<String> qualificationCodes) {
    private enum Education { HIGH_SCHOOL, ASSOCIATE, BACHELOR, MASTER, DOCTORATE }
    private static final Set<String> FIELDS = Set.of("displayName", "title", "summary", "education",
            "experience", "skills", "roles", "cities", "industries", "employmentTypes", "workModes",
            "degree", "kpssType", "kpssYear", "kpssScore", "languageExams", "qualificationCodes");

    static CareerProfile parse(JsonNode body, JobNormalizer normalizer) {
        if (!body.isObject() || !FIELDS.containsAll(body.propertyNames())) throw new IllegalArgumentException();
        var input = new Input(body, normalizer);
        String education = input.text("education", 20);
        String experience = input.text("experience", 20);
        if (!education.isEmpty()) Education.valueOf(education);
        if (!experience.isEmpty()) JobLevel.valueOf(experience);
        String year = input.text("kpssYear",4);
        String score = input.text("kpssScore",14).replace(',', '.');
        if (!year.matches("([2-9][0-9]{3})?") || (!score.isEmpty() &&
                (!score.matches("[0-9]{1,3}([.][0-9]{1,10})?") ||
                new java.math.BigDecimal(score).compareTo(java.math.BigDecimal.valueOf(100)) > 0)))
            throw new IllegalArgumentException();
        return new CareerProfile(input.text("displayName", 80), input.text("title", 120),
                input.text("summary", 600), education, experience,
                input.list("skills", 30, normalizer::normalizeSkill),
                input.list("roles", 10, value -> normalizer.fold(normalizer.text(value, 80))),
                input.list("cities", 10, code -> {
                    if (!normalizer.validCity(code)) throw new IllegalArgumentException();
                    return code;
                }),
                input.list("industries", 10, value -> normalizer.fold(normalizer.text(value, 80))),
                input.list("employmentTypes", 3, value -> EmploymentType.valueOf(value).name()),
                input.list("workModes", 3, value -> WorkMode.valueOf(value).name()),
                input.text("degree",160), input.text("kpssType",32), year, score,
                input.list("languageExams",10, value -> normalizer.text(value,80)),
                input.list("qualificationCodes",10, value -> {
                    String code = normalizer.text(value,32);
                    if (!code.matches("[a-zA-Z0-9.-]+")) throw new IllegalArgumentException();
                    return code.toUpperCase(java.util.Locale.ROOT);
                }));
    }

    private record Input(JsonNode body, JobNormalizer normalizer) {
        String text(String field, int limit) {
            var node = body.path(field);
            if (node.isMissingNode() || node.isNull()) return "";
            if (!node.isString()) throw new IllegalArgumentException();
            return node.asString().isBlank() ? "" : normalizer.text(node.asString(), limit);
        }

        List<String> list(String field, int limit, UnaryOperator<String> normalize) {
            var nodes = body.path(field);
            if (nodes.isMissingNode() || nodes.isNull()) return List.of();
            if (!nodes.isArray() || nodes.size() > limit) throw new IllegalArgumentException();
            var result = new LinkedHashSet<String>();
            for (var node : nodes) {
                if (!node.isString()) throw new IllegalArgumentException();
                result.add(normalize.apply(node.asString()));
            }
            return List.copyOf(result);
        }
    }
}
