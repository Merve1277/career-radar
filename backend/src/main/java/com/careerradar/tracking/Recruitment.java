package com.careerradar.tracking;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;

import static com.careerradar.tracking.ApplicationInput.*;

record Recruitment(Category category, String applicationUrl, Integer quota, String employmentType,
                   String recruitmentType, String opensOn, String deadlineTime, String examOn,
                   String kpssType, Integer kpssYear, BigDecimal minimumScore, String education,
                   String degrees, String codes, String requirements, String documents,
                   Boolean remindWeek, Boolean remindThree, Boolean remindOne) {
    enum Category { PUBLIC, BANK, DEFENSE, PRIVATE }

    static Recruitment from(ResultSet r) throws SQLException {
        String category = r.getString("category");
        LocalTime time = r.getObject("deadline_time", LocalTime.class);
        return new Recruitment(category == null ? null : Category.valueOf(category),
                r.getString("application_url"), r.getObject("quota", Integer.class),
                r.getString("employment_type"), r.getString("recruitment_type"), r.getString("opens_on"),
                time == null ? null : time.toString(), r.getString("exam_on"), r.getString("kpss_type"),
                r.getObject("kpss_year", Integer.class), r.getBigDecimal("minimum_score"),
                r.getString("education"), r.getString("degrees"), r.getString("codes"),
                r.getString("requirements"), r.getString("documents"), r.getBoolean("remind_week"),
                r.getBoolean("remind_three"), r.getBoolean("remind_one"));
    }

    Object[] values(LocalDate closing, LocalDate applied) {
        LocalDate opening = date(opensOn);
        if ((opening != null && ((closing != null && closing.isBefore(opening))
                || (applied != null && applied.isBefore(opening))))
                || (quota != null && (quota < 1 || quota > 1000000))
                || (kpssYear != null && (kpssYear < 2000 || kpssYear > 9999))
                || (minimumScore != null && (minimumScore.signum() < 0 || minimumScore.scale() > 10
                || minimumScore.compareTo(BigDecimal.valueOf(100)) > 0))) throw invalid();
        String time = text(deadlineTime, 5, false);
        if (time != null && (closing == null || !time.matches("([01][0-9]|2[0-3]):[0-5][0-9]"))) throw invalid();
        return new Object[]{category == null ? null : category.name(), url(applicationUrl), quota,
                text(employmentType,100,false), text(recruitmentType,120,false), opening,
                time == null ? null : LocalTime.parse(time), date(examOn), text(kpssType,32,false),
                kpssYear, minimumScore, text(education,250,false), text(degrees,1000,false),
                text(codes,500,false), text(requirements,2000,false), text(documents,2000,false),
                Boolean.TRUE.equals(remindWeek), Boolean.TRUE.equals(remindThree), Boolean.TRUE.equals(remindOne)};
    }
}
