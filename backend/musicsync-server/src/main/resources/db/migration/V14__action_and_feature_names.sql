-- BE-1: a short display name, separate from the long-form description.
-- Backfilled from description: up to the first period, or the first 60
-- characters, whichever is shorter. Empty results become 'Unnamed'.
ALTER TABLE actions ADD COLUMN name VARCHAR(120);
ALTER TABLE features ADD COLUMN name VARCHAR(120);

UPDATE actions
SET name = COALESCE(
        NULLIF(TRIM(LEFT(description, LEAST(
                COALESCE(NULLIF(POSITION('.' IN description), 0) - 1, 60),
                60))), ''),
        'Unnamed');

UPDATE features
SET name = COALESCE(
        NULLIF(TRIM(LEFT(description, LEAST(
                COALESCE(NULLIF(POSITION('.' IN description), 0) - 1, 60),
                60))), ''),
        'Unnamed');

ALTER TABLE actions ALTER COLUMN name SET NOT NULL;
ALTER TABLE features ALTER COLUMN name SET NOT NULL;
