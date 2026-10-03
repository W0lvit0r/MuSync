-- V39 (character creation part B2b, decisions F1/F8/F9).

-- F1: the FEAT choice a feat fills; null = not attached (PDF feats).
ALTER TABLE character_feats ADD COLUMN choice_feature_id bigint REFERENCES features (id) ON DELETE SET NULL;
CREATE INDEX character_feats_choice_feature_id_idx ON character_feats (choice_feature_id);

-- F1/F7: a feat's proficiency picks (Skilled, Linguist, Weapon Master).
ALTER TABLE character_feat_picks ADD COLUMN proficiency_value varchar(64);
ALTER TABLE character_feat_picks ADD COLUMN skill_definition_id bigint REFERENCES skill_definitions (id);
ALTER TABLE character_feat_picks DROP CONSTRAINT character_feat_picks_one_value;
ALTER TABLE character_feat_picks ADD CONSTRAINT character_feat_picks_one_value
    CHECK (num_nonnulls(option_feature_id, ability, spell_id, proficiency_value, skill_definition_id) = 1);

-- F9: a proficiency choice may offer a second category (Skilled: skills or tools).
ALTER TABLE features ADD COLUMN second_proficiency_category varchar(16);
ALTER TABLE features ADD CONSTRAINT features_second_proficiency_category_check
    CHECK (second_proficiency_category IN ('ARMOR', 'WEAPON', 'TOOL', 'SKILL', 'LANGUAGE'));
-- F8: an ability choice whose picks also grant that saving throw (Resilient).
ALTER TABLE features ADD COLUMN grants_saving_throw boolean NOT NULL DEFAULT false;
