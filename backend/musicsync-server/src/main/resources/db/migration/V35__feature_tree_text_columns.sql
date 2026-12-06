-- Species seeding (owner ruling S1, 2026-09-27): SRD trait and feature text
-- runs well past 255 characters, and class features and subclasses are
-- longer still. The feature tree's free-text columns, varchar(255) since V1,
-- become text. Widening varchar to text is a metadata-only change in
-- Postgres, so no table rewrite and no data change.
ALTER TABLE features ALTER COLUMN description TYPE text;
ALTER TABLE actions ALTER COLUMN description TYPE text;
ALTER TABLE passives ALTER COLUMN name TYPE text;
ALTER TABLE passives ALTER COLUMN description TYPE text;
