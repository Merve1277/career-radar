CREATE TABLE accounts (
    id UUID PRIMARY KEY,
    issuer VARCHAR(512) NOT NULL CHECK (length(trim(issuer)) > 0),
    subject VARCHAR(255) NOT NULL CHECK (length(trim(subject)) > 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (issuer, subject)
);
