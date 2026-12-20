CREATE TABLE sources (
    id UUID PRIMARY KEY,
    code VARCHAR(80) NOT NULL UNIQUE,
    name VARCHAR(200) NOT NULL,
    kind VARCHAR(30) NOT NULL CHECK (kind IN ('BANK', 'DEFENSE', 'TECHNOLOGY', 'TECHNOPARK', 'PUBLIC', 'ATS', 'JOB_API', 'SYNTHETIC')),
    official_url VARCHAR(2048),
    status VARCHAR(30) NOT NULL CHECK (status IN ('VERIFIED', 'MANUAL_ONLY', 'PERMISSION_REQUIRED', 'UNVERIFIED')),
    is_demo BOOLEAN NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    permission_ref VARCHAR(500),
    researched_at DATE,
    review_at DATE,
    interval_minutes INTEGER NOT NULL DEFAULT 360 CHECK (interval_minutes > 0),
    next_run_at TIMESTAMPTZ,
    last_success_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (id, is_demo),
    CHECK (NOT enabled OR (status = 'VERIFIED' AND permission_ref IS NOT NULL)),
    CHECK (is_demo = (kind = 'SYNTHETIC'))
);

CREATE TABLE ingestion_runs (
    id UUID PRIMARY KEY,
    source_id UUID NOT NULL REFERENCES sources(id),
    started_at TIMESTAMPTZ NOT NULL,
    finished_at TIMESTAMPTZ,
    status VARCHAR(10) NOT NULL CHECK (status IN ('RUNNING', 'SUCCESS', 'PARTIAL', 'FAILED')),
    fetched_count INTEGER NOT NULL DEFAULT 0 CHECK (fetched_count >= 0),
    accepted_count INTEGER NOT NULL DEFAULT 0 CHECK (accepted_count >= 0),
    rejected_count INTEGER NOT NULL DEFAULT 0 CHECK (rejected_count >= 0),
    error_code VARCHAR(50),
    UNIQUE (id, source_id),
    CHECK (accepted_count + rejected_count <= fetched_count),
    CHECK ((status = 'RUNNING') = (finished_at IS NULL)),
    CHECK (finished_at IS NULL OR finished_at >= started_at)
);

CREATE UNIQUE INDEX ingestion_one_running_per_source ON ingestion_runs (source_id) WHERE status = 'RUNNING';
CREATE INDEX ingestion_runs_source_started ON ingestion_runs (source_id, started_at DESC);

CREATE TABLE jobs (
    id UUID PRIMARY KEY,
    is_demo BOOLEAN NOT NULL,
    dedup_key CHAR(64),
    first_published_at TIMESTAMPTZ NOT NULL,
    closed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    UNIQUE (id, is_demo),
    UNIQUE (is_demo, dedup_key)
);

CREATE TABLE listings (
    id UUID PRIMARY KEY,
    source_id UUID NOT NULL,
    external_id VARCHAR(200) NOT NULL,
    job_id UUID NOT NULL,
    is_demo BOOLEAN NOT NULL,
    last_seen_run_id UUID,
    last_seen_at TIMESTAMPTZ NOT NULL,
    missing_count INTEGER NOT NULL DEFAULT 0 CHECK (missing_count >= 0),
    active BOOLEAN NOT NULL,
    title VARCHAR(300) NOT NULL,
    company VARCHAR(200) NOT NULL,
    normalized_title VARCHAR(600) NOT NULL,
    normalized_company VARCHAR(400) NOT NULL,
    city_code CHAR(2) CHECK (city_code IS NULL OR city_code ~ '^(0[1-9]|[1-7][0-9]|8[01])$'),
    level VARCHAR(10) CHECK (level IN ('INTERN', 'NEW_GRAD', 'JUNIOR')),
    work_mode VARCHAR(10) CHECK (work_mode IN ('REMOTE', 'HYBRID', 'ONSITE')),
    skills TEXT[] NOT NULL DEFAULT '{}',
    apply_url VARCHAR(2048),
    posted_at TIMESTAMPTZ,
    expires_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    FOREIGN KEY (source_id, is_demo) REFERENCES sources(id, is_demo),
    FOREIGN KEY (job_id, is_demo) REFERENCES jobs(id, is_demo),
    FOREIGN KEY (last_seen_run_id, source_id) REFERENCES ingestion_runs(id, source_id) ON DELETE SET NULL (last_seen_run_id),
    UNIQUE (source_id, external_id),
    CHECK (cardinality(skills) <= 30),
    CHECK (is_demo OR apply_url IS NOT NULL),
    CHECK (NOT is_demo OR apply_url IS NULL)
);

CREATE INDEX jobs_open_order ON jobs (first_published_at DESC, id DESC) WHERE closed_at IS NULL;
CREATE INDEX listings_job_active ON listings (job_id, active);
CREATE INDEX sources_ready ON sources (enabled, next_run_at);
