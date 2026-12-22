CREATE TABLE applications (
    id UUID PRIMARY KEY,
    account_id UUID NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    job_id UUID REFERENCES jobs(id) ON DELETE SET NULL,
    demo BOOLEAN NOT NULL,
    company VARCHAR(160) NOT NULL CHECK (btrim(company) <> ''),
    position_title VARCHAR(200) NOT NULL CHECK (btrim(position_title) <> ''),
    city VARCHAR(80),
    official_url VARCHAR(2048) CHECK (official_url LIKE 'https://%'),
    deadline DATE,
    applied_on DATE,
    interview_on DATE,
    notes VARCHAR(3000),
    status VARCHAR(16) NOT NULL CHECK (status IN ('PLANNED','APPLIED','INTERVIEW','OFFER','REJECTED','WITHDRAWN')),
    version INTEGER NOT NULL DEFAULT 0 CHECK (version >= 0),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp(),
    CHECK (job_id IS NULL OR demo),
    CHECK (interview_on >= applied_on),
    UNIQUE (account_id, job_id)
);
CREATE UNIQUE INDEX applications_manual_url ON applications(account_id, official_url) WHERE job_id IS NULL;
CREATE INDEX applications_recent ON applications(account_id, updated_at DESC, id);

CREATE TABLE application_history (
    application_id UUID NOT NULL REFERENCES applications(id) ON DELETE CASCADE,
    version INTEGER NOT NULL,
    status VARCHAR(16) NOT NULL,
    changed_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (application_id, version)
);

CREATE FUNCTION record_application_status() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'INSERT' OR NEW.status IS DISTINCT FROM OLD.status THEN
        INSERT INTO application_history VALUES (NEW.id, NEW.version, NEW.status, NEW.updated_at);
    END IF;
    RETURN NEW;
END $$;

CREATE TRIGGER application_status_history AFTER INSERT OR UPDATE OF status ON applications
    FOR EACH ROW EXECUTE FUNCTION record_application_status();
