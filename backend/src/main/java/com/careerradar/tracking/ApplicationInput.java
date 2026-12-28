package com.careerradar.tracking;

import java.net.URI;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

record ApplicationInput(UUID jobId, Boolean demo, String company, String position, String city, String officialUrl,
                        String deadline, String appliedOn, String interviewOn, String notes, Status status, Integer version,
                        Recruitment recruitment) {
    enum Status { PLANNED, APPLIED, INTERVIEW, OFFER, REJECTED, WITHDRAWN }

    static ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST);
    }

    static String text(String raw, int max, boolean required) {
        String value = raw == null ? "" : raw.strip();
        if ((required && value.isEmpty()) || value.length() > max
                || value.codePoints().anyMatch(c -> Character.isISOControl(c) && c != '\n' && c != '\r')) throw invalid();
        return value.isEmpty() ? null : value;
    }

    static String url(String raw) {
        String value = text(raw, 2048, false);
        if (value == null) return null;
        try {
            var uri = URI.create(value);
            String host = uri.getHost();
            if (!"https".equals(uri.getScheme()) || uri.getRawUserInfo() != null || uri.getPort() > 65535
                    || uri.getPort() == 0 || host == null || !host.matches("(?i)[a-z0-9.-]+[.][a-z]{2,63}")
                    || host.toLowerCase(java.util.Locale.ROOT).endsWith(".localhost")) throw invalid();
            return value;
        } catch (IllegalArgumentException e) {
            throw invalid();
        }
    }

    static LocalDate date(String value) {
        if (value == null || value.isBlank()) return null;
        if (!value.matches("[1-9][0-9]{3}-[0-9]{2}-[0-9]{2}")) throw invalid();
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw invalid();
        }
    }

    Object[] values() {
        LocalDate applied = date(appliedOn);
        LocalDate interview = date(interviewOn);
        if (status == null || (applied != null && (applied.isAfter(LocalDate.now(ZoneId.of("Europe/Istanbul")))
                || (interview != null && interview.isBefore(applied))))) throw invalid();
        return new Object[]{text(company, 160, true), text(position, 200, true), text(city, 80, false),
                url(officialUrl), date(deadline), applied, interview, text(notes, 3000, false), status.name()};
    }
}
