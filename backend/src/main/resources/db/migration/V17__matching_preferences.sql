ALTER TABLE monitoring_preferences ADD COLUMN relevant_only boolean NOT NULL DEFAULT false;
ALTER TABLE career_profiles ADD CONSTRAINT matching_fields CHECK (
    length(profile->>'degree') <= 160 AND length(profile->>'kpssType') <= 32
    AND (coalesce(profile->>'kpssYear','') ~ '^([2-9][0-9]{3})?$')
    AND (nullif(profile->>'kpssScore','')::numeric BETWEEN 0 AND 100)
    AND jsonb_array_length(profile->'languageExams') <= 10
    AND jsonb_array_length(profile->'qualificationCodes') <= 10
);
