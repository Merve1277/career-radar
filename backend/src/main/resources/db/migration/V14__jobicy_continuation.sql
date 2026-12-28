ALTER TABLE ingestion_source_state
    ADD COLUMN jobicy_cursor text,
    ADD COLUMN jobicy_cursor_until timestamptz,
    ADD CONSTRAINT valid_jobicy_checkpoint CHECK (
        (jobicy_cursor IS NULL) = (jobicy_cursor_until IS NULL)
        AND length(jobicy_cursor) BETWEEN 1 AND 4096
    );
