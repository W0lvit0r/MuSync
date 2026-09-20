-- Adds the fields that say how a spell is resisted: whether it calls for
-- an attack roll, and which ability the TARGET saves with. This is the
-- other side of the Damage.spell relationship V21 introduced -- no column
-- is added for Spell.damages, since damages.spell_id (owned by Damage)
-- already carries that relationship.

-- attack_roll is NOT NULL. spells already holds rows in every deployed
-- environment (roughly 319 SRD spells from the Open5e import alone), so
-- the ALTER needs an explicit SQL DEFAULT to backfill them -- a Java field
-- initialiser only serves objects created after this migration runs.
ALTER TABLE spells ADD COLUMN attack_roll boolean NOT NULL DEFAULT false;

ALTER TABLE spells ADD COLUMN save_ability VARCHAR(255);
ALTER TABLE spells ADD CONSTRAINT spells_save_ability_check
    CHECK (save_ability IN ('STR', 'DEX', 'CON', 'INT', 'WIS', 'CHA'));
