ALTER TABLE character_spells
    ADD COLUMN last_modified_by BIGINT,
    ADD COLUMN last_modified_at TIMESTAMPTZ;
