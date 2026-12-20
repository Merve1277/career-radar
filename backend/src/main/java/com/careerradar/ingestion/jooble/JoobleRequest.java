package com.careerradar.ingestion.jooble;

import com.careerradar.ingestion.JobSearchQuery;
import com.fasterxml.jackson.annotation.JsonProperty;

record JoobleRequest(String keywords, String location, int page,
                     @JsonProperty("ResultOnPage") int resultOnPage) {
    static JoobleRequest from(JobSearchQuery query) {
        return new JoobleRequest(query.keywords(), query.location(), query.page(), query.size());
    }

    @Override
    public String toString() {
        return "JoobleRequest[redacted]";
    }
}
