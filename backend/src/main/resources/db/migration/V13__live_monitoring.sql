ALTER TABLE ingestion_source_state ADD COLUMN last_request_at timestamptz;
ALTER TABLE ingestion_runs
    ADD COLUMN discovered_count integer NOT NULL DEFAULT 0 CHECK (discovered_count >= 0),
    ADD COLUMN updated_count integer NOT NULL DEFAULT 0 CHECK (updated_count >= 0),
    ADD COLUMN active_count integer NOT NULL DEFAULT 0 CHECK (active_count >= 0),
    ADD COLUMN closed_count integer NOT NULL DEFAULT 0 CHECK (closed_count >= 0),
    ADD COLUMN unknown_count integer NOT NULL DEFAULT 0 CHECK (unknown_count >= 0);

CREATE TABLE monitoring_preferences (
    account_id uuid PRIMARY KEY REFERENCES accounts(id) ON DELETE CASCADE,
    enabled boolean NOT NULL,
    baseline timestamptz NOT NULL DEFAULT clock_timestamp()
);
CREATE TABLE opportunity_notifications (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    account_id uuid NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    job_id uuid NOT NULL,
    is_demo boolean NOT NULL DEFAULT false CHECK (NOT is_demo),
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    read_at timestamptz,
    FOREIGN KEY (job_id,is_demo) REFERENCES jobs(id,is_demo),
    UNIQUE(account_id,job_id)
);
CREATE INDEX notifications_recent ON opportunity_notifications(account_id,created_at DESC,id);
CREATE INDEX listings_verification_queue ON listings(source_id,verified_at,external_id) WHERE NOT is_demo;
