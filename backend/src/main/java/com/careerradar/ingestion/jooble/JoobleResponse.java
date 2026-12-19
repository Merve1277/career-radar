package com.careerradar.ingestion.jooble;

import java.util.List;

record JoobleResponse(Long totalCount, List<JoobleJobDto> jobs) {
    @Override
    public String toString() {
        return "JoobleResponse[redacted]";
    }
}
