-- Damages can now be owned by a Spell instead of an Action -- the same
-- dual-owner shape Action and Passive already use for feature vs
-- catalogItem (MUSYNC-220 / V10). Also adds the fields that let a damage
-- row express "your spellcasting ability modifier" rather than a literal
-- number: value_source, ability_ref and cast_quantity.
ALTER TABLE damages ADD COLUMN spell_id BIGINT REFERENCES spells (id);

-- value_source and cast_quantity are NOT NULL. damages already holds rows
-- in every deployed environment, so the ALTER needs an explicit SQL
-- DEFAULT to backfill them -- a Java field initialiser only serves objects
-- created after this migration runs.
ALTER TABLE damages ADD COLUMN value_source VARCHAR(255) NOT NULL DEFAULT 'FLAT';
ALTER TABLE damages ADD CONSTRAINT damages_value_source_check
    CHECK (value_source IN ('FLAT', 'ABILITY_MODIFIER', 'PROFICIENCY_BONUS'));

ALTER TABLE damages ADD COLUMN ability_ref VARCHAR(255);
ALTER TABLE damages ADD CONSTRAINT damages_ability_ref_check
    CHECK (ability_ref IN ('STR', 'DEX', 'CON', 'INT', 'WIS', 'CHA'));

ALTER TABLE damages ADD COLUMN cast_quantity INTEGER NOT NULL DEFAULT 1;

-- Safety net for the rule the service layer enforces via
-- Damage.hasExactlyOneOwner(): every damages row belongs to exactly one of
-- action_id / spell_id. Existing rows already satisfy this -- they all
-- have action_id set and spell_id is NULL by default on the new column.
ALTER TABLE damages ADD CONSTRAINT damages_single_owner
    CHECK ((action_id IS NOT NULL AND spell_id IS NULL) OR (action_id IS NULL AND spell_id IS NOT NULL));
