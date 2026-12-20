package com.careerradar.ingestion;

import java.util.List;

import com.careerradar.catalog.IncomingJob;

/** In-process fixture adapter. It performs no network operations. */
public final class SyntheticJobSourceAdapter implements JobSourceAdapter {
    private final String sourceCode;
    private final List<IncomingJob> records;

    public SyntheticJobSourceAdapter(String sourceCode, List<IncomingJob> records) {
        this.sourceCode = sourceCode;
        this.records = List.copyOf(records);
    }

    @Override
    public String sourceCode() {
        return sourceCode;
    }

    @Override
    public boolean supportsScheduledIngestion() {
        return true;
    }

    @Override
    public JobPage fetch(String cursor, int limit) {
        if (limit <= 0 || limit > 100) {
            throw new IngestionException(IngestionError.INVALID_PAGE);
        }
        int offset;
        try {
            offset = cursor == null ? 0 : Integer.parseInt(cursor);
        } catch (NumberFormatException invalid) {
            throw new IngestionException(IngestionError.INVALID_CURSOR);
        }
        if (offset < 0 || offset > records.size()) {
            throw new IngestionException(IngestionError.INVALID_CURSOR);
        }
        int end = Math.min(offset + limit, records.size());
        boolean complete = end == records.size();
        return new JobPage(records.subList(offset, end), complete ? null : Integer.toString(end), complete);
    }
}
