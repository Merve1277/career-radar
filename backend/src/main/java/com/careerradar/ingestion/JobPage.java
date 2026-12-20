package com.careerradar.ingestion;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.careerradar.catalog.IncomingJob;

public record JobPage(List<IncomingJob> records, String nextCursor, boolean complete) {
    public JobPage {
        records = Collections.unmodifiableList(new ArrayList<>(records));
    }
}
