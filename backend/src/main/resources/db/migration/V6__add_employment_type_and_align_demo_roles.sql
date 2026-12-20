ALTER TABLE listings ADD COLUMN employment_type VARCHAR(16)
    CHECK (employment_type IN ('FULL_TIME', 'PART_TIME', 'INTERNSHIP'));

-- Restrict the correction to the original local fixtures. Identity columns are unchanged.
UPDATE listings l
SET level = r.level, work_mode = r.mode, employment_type = r.employment, updated_at = CURRENT_TIMESTAMP
FROM sources s, (VALUES
    ('Demo — Java Intern', 'INTERN', 'HYBRID', 'INTERNSHIP'),
    ('Demo — Frontend New Graduate', 'NEW_GRAD', 'REMOTE', 'PART_TIME'),
    ('Demo — Junior Test Engineer', 'JUNIOR', 'ONSITE', 'FULL_TIME'),
    ('Demo — Data Intern', 'INTERN', 'REMOTE', 'INTERNSHIP'),
    ('Demo — Junior Backend Engineer', 'JUNIOR', 'HYBRID', 'FULL_TIME'),
    ('Demo — Cloud Intern', 'INTERN', 'HYBRID', 'INTERNSHIP'),
    ('Demo — Graduate Developer', 'NEW_GRAD', 'ONSITE', 'FULL_TIME'),
    ('Demo — Junior Mobile Engineer', 'JUNIOR', 'REMOTE', 'PART_TIME'),
    ('Demo — Security Intern', 'INTERN', 'HYBRID', 'INTERNSHIP'),
    ('Demo — Junior QA Engineer', 'JUNIOR', 'ONSITE', 'FULL_TIME')
) AS r(title, level, mode, employment)
WHERE l.source_id = s.id AND s.is_demo AND l.is_demo AND l.title = r.title
  AND l.company IN ('Demo Fictional Studio 1', 'Demo Fictional Studio 2', 'Demo Fictional Studio 3')
  AND ((s.code = 'DEMO_JSON' AND l.external_id ~ '^json-[0-9]$')
    OR (s.code = 'DEMO_FEED' AND l.external_id ~ '^feed-([7-9]|1[0-6])$'));
