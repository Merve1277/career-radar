-- No fallback copy or inferred application dates for existing listings.
ALTER TABLE listings ADD COLUMN description TEXT, ADD COLUMN requirements TEXT;
