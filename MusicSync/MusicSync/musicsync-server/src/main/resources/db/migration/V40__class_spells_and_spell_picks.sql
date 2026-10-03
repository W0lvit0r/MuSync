-- V40 (character creation part B3a, decisions S1/S8/S12).

-- S1: the standard class lists of the seeded spells; global.
CREATE TABLE class_spells (
    class_id bigint NOT NULL REFERENCES classes (id) ON DELETE CASCADE,
    spell_id bigint NOT NULL REFERENCES spells (id) ON DELETE CASCADE,
    PRIMARY KEY (class_id, spell_id)
);
CREATE INDEX class_spells_spell_id_idx ON class_spells (spell_id);

-- S12: a spell is the fifth value kind of a class / subclass / species pick.
ALTER TABLE character_picks ADD COLUMN spell_id bigint REFERENCES spells (id) ON DELETE RESTRICT;
CREATE INDEX character_picks_spell_id_idx ON character_picks (spell_id);
ALTER TABLE character_picks DROP CONSTRAINT character_picks_one_value;
ALTER TABLE character_picks ADD CONSTRAINT character_picks_one_value
    CHECK (num_nonnulls(option_feature_id, proficiency_value, skill_definition_id, ability, spell_id) = 1);

-- S6/S8: what a SPELLS choice offers and how its picked spells are available.
ALTER TABLE features ADD COLUMN ritual_only boolean NOT NULL DEFAULT false;
ALTER TABLE features ADD COLUMN attack_roll_only boolean NOT NULL DEFAULT false;
ALTER TABLE features ADD COLUMN spell_access varchar(16);
ALTER TABLE features ADD CONSTRAINT features_spell_access_check
    CHECK (spell_access IN ('ALWAYS', 'AT_WILL', 'LIMITED'));
ALTER TABLE features ADD COLUMN spell_uses integer;
ALTER TABLE features ADD COLUMN spell_regain_at varchar(16);
-- Narrower than RegainAt on purpose (plan P5).
ALTER TABLE features ADD CONSTRAINT features_spell_regain_at_check
    CHECK (spell_regain_at IN ('SHORT_REST', 'LONG_REST'));

-- S12: a use counter owned by a picked spell.
ALTER TABLE character_use_state ADD COLUMN character_pick_id bigint REFERENCES character_picks (id) ON DELETE CASCADE;
ALTER TABLE character_use_state ADD COLUMN character_feat_pick_id bigint REFERENCES character_feat_picks (id) ON DELETE CASCADE;
ALTER TABLE character_use_state DROP CONSTRAINT character_use_state_one_source;
ALTER TABLE character_use_state ADD CONSTRAINT character_use_state_one_source
    CHECK (num_nonnulls(feature_id, spell_effect_id, character_pick_id, character_feat_pick_id) = 1);
CREATE UNIQUE INDEX character_use_state_pick_key ON character_use_state (character_pick_id)
    WHERE character_pick_id IS NOT NULL;
CREATE UNIQUE INDEX character_use_state_feat_pick_key ON character_use_state (character_feat_pick_id)
    WHERE character_feat_pick_id IS NOT NULL;
