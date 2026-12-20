package com.careerradar.ingestion.jooble;

record JoobleJobDto(Long id, String title, String company, String location, String link,
                    String source, String type, String salary, String snippet, String updated) {
    @Override
    public String toString() {
        return "JoobleJobDto[redacted]";
    }
}
