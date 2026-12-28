ALTER TABLE listings
    ADD COLUMN availability varchar(12) CHECK (availability IN ('ACTIVE','CLOSED','UNKNOWN')),
    ADD COLUMN eligibility varchar(16) CHECK (eligibility IN ('TURKIYE','WORLDWIDE','UNCONFIRMED')),
    ADD COLUMN region text,
    ADD COLUMN source_levels text,
    ADD COLUMN source_types text,
    ADD COLUMN verified_at timestamptz,
    ADD CONSTRAINT verified_listing CHECK (availability IS NULL OR
        (NOT is_demo AND verified_at IS NOT NULL AND eligibility IS NOT NULL
        AND active = (availability = 'ACTIVE')));

-- Replace V11's demo-only catalog restriction with a source-bound provenance check.
ALTER TABLE applications DROP CONSTRAINT applications_check;
ALTER TABLE applications ADD CONSTRAINT application_origin
    FOREIGN KEY (job_id, demo) REFERENCES jobs(id, is_demo) ON DELETE SET NULL (job_id);

INSERT INTO sources (id, code, name, kind, official_url, status, is_demo, enabled, permission_ref, researched_at)
VALUES ('c475311f-a001-47b2-997e-235f910d3a62','JOBICY','Jobicy','JOB_API',
        'https://jobicy.com/jobs-rss-feed','VERIFIED',false,false,'jobicy-local-review',DATE '2026-12-22');
