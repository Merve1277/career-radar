-- Establish a versioned foundation without introducing product tables.
CREATE TABLE foundation_metadata (
    name VARCHAR(64) PRIMARY KEY,
    value VARCHAR(64) NOT NULL
);

INSERT INTO foundation_metadata (name, value)
VALUES ('schema_version', '1');
