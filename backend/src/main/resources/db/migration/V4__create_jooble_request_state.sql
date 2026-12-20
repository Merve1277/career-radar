-- Persist a conservative per-source daily request budget without storing credentials.
CREATE TABLE jooble_request_state (
    source_id UUID PRIMARY KEY REFERENCES sources(id),
    utc_date DATE NOT NULL,
    request_count INTEGER NOT NULL CHECK (request_count BETWEEN 0 AND 80),
    blocked_until TIMESTAMPTZ,
    access_denied BOOLEAN NOT NULL DEFAULT FALSE
);
