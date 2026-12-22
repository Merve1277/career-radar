CREATE TABLE saved_jobs (
    account_id UUID NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    job_id UUID NOT NULL REFERENCES jobs(id) ON DELETE CASCADE,
    saved_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (account_id, job_id)
);

CREATE INDEX saved_jobs_by_date ON saved_jobs (account_id, saved_at DESC, job_id DESC);
CREATE INDEX saved_jobs_by_job ON saved_jobs (job_id);
