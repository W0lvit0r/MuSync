-- V46: the backgrounds a character has received gold from. A background's
-- gold comes only the first time a character takes it; switching back to one
-- adds its items again but no gold.
CREATE TABLE character_background_gold (
    character_id bigint NOT NULL REFERENCES characters (id) ON DELETE CASCADE,
    background_id bigint NOT NULL REFERENCES backgrounds (id) ON DELETE CASCADE,
    CONSTRAINT character_background_gold_key UNIQUE (character_id, background_id)
);
CREATE INDEX character_background_gold_background_idx ON character_background_gold (background_id);

-- A native character linked to a background received its gold when it took
-- it. An imported character never receives gold, so it gets no row.
INSERT INTO character_background_gold (character_id, background_id)
SELECT id, background_id FROM characters WHERE background_id IS NOT NULL AND NOT imported;
