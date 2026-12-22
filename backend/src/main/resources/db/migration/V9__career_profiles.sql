CREATE TABLE career_profiles (
    account_id UUID PRIMARY KEY REFERENCES accounts(id) ON DELETE CASCADE,
    profile JSONB NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHECK (jsonb_typeof(profile) = 'object'),
    CHECK (length(profile->>'displayName') <= 80 AND length(profile->>'title') <= 120
        AND length(profile->>'summary') <= 600),
    CHECK (profile->>'experience' IN ('', 'INTERN', 'NEW_GRAD', 'JUNIOR')),
    CHECK (profile->>'education' IN ('', 'HIGH_SCHOOL', 'ASSOCIATE', 'BACHELOR', 'MASTER', 'DOCTORATE')),
    CHECK (jsonb_array_length(profile->'skills') <= 30
        AND jsonb_array_length(profile->'roles') <= 10
        AND jsonb_array_length(profile->'cities') <= 10
        AND jsonb_array_length(profile->'industries') <= 10),
    CHECK ((profile->'employmentTypes') <@ '["FULL_TIME","PART_TIME","INTERNSHIP"]'::jsonb
        AND (profile->'workModes') <@ '["REMOTE","HYBRID","ONSITE"]'::jsonb)
);
