-- Only explicitly approved local fixtures may be scheduled at this stage.
ALTER TABLE sources ADD COLUMN scheduled_enabled BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE sources ADD CONSTRAINT sources_scheduled_demo_only CHECK (
    NOT scheduled_enabled OR (
        is_demo AND kind = 'SYNTHETIC' AND status = 'VERIFIED'
        AND permission_ref IS NOT NULL AND permission_ref = 'internal-synthetic-fixture'
    )
);
UPDATE sources SET scheduled_enabled = TRUE WHERE code IN ('DEMO_JSON', 'DEMO_FEED')
    AND is_demo AND status = 'VERIFIED' AND permission_ref = 'internal-synthetic-fixture';

ALTER TABLE ingestion_runs ADD COLUMN attempt_count INTEGER NOT NULL DEFAULT 0 CHECK (attempt_count >= 0);
ALTER TABLE ingestion_runs ADD COLUMN retry_count INTEGER NOT NULL DEFAULT 0 CHECK (retry_count >= 0);
ALTER TABLE ingestion_runs ADD COLUMN duration_ms BIGINT;
ALTER TABLE ingestion_runs ADD CONSTRAINT ingestion_retry_bound CHECK (retry_count <= attempt_count);

-- Legacy RUNNING rows predate lease ownership. Quiesce old workers before applying V5.
UPDATE ingestion_runs SET status = 'FAILED', error_code = 'INTERRUPTED',
    finished_at = GREATEST(clock_timestamp(), started_at)
WHERE status = 'RUNNING';
UPDATE ingestion_runs SET duration_ms = GREATEST(0, (EXTRACT(EPOCH FROM (finished_at - started_at)) * 1000)::BIGINT)
WHERE finished_at IS NOT NULL;
ALTER TABLE ingestion_runs ADD CONSTRAINT ingestion_duration_complete CHECK (
    (status = 'RUNNING' AND duration_ms IS NULL) OR
    (status <> 'RUNNING' AND duration_ms IS NOT NULL AND duration_ms >= 0)
);

CREATE TABLE ingestion_source_state (
    source_id UUID PRIMARY KEY REFERENCES sources(id),
    lease_token UUID,
    lease_until TIMESTAMPTZ,
    next_run_at TIMESTAMPTZ,
    blocked_until TIMESTAMPTZ,
    access_denied BOOLEAN NOT NULL DEFAULT FALSE,
    utc_date DATE,
    attempt_count INTEGER NOT NULL DEFAULT 0 CHECK (attempt_count >= 0),
    CHECK ((lease_token IS NULL) = (lease_until IS NULL)),
    CHECK (utc_date IS NOT NULL OR attempt_count = 0),
    FOREIGN KEY (lease_token, source_id) REFERENCES ingestion_runs(id, source_id)
);
CREATE INDEX ingestion_lease_expiry ON ingestion_source_state (lease_until) WHERE lease_token IS NOT NULL;
CREATE INDEX ingestion_due ON ingestion_source_state (next_run_at);
