-- V38 (character creation part B2a, decisions D8/D10 + plan P6).

-- D8: an ability is the fourth value kind of a pick. The same ability may be
-- stored twice for one choice (Ability Score Improvement: +2 to one score).
ALTER TABLE character_picks ADD COLUMN ability varchar(16);
ALTER TABLE character_picks ADD CONSTRAINT character_picks_ability_check
    CHECK (ability IN ('STR', 'DEX', 'CON', 'INT', 'WIS', 'CHA'));
ALTER TABLE character_picks DROP CONSTRAINT character_picks_one_value;
ALTER TABLE character_picks ADD CONSTRAINT character_picks_one_value
    CHECK (num_nonnulls(option_feature_id, proficiency_value, skill_definition_id, ability) = 1);

-- D10: imported characters carry the PDF's final numbers. Only the PDF import
-- writes a proficiency bonus, "Imported adjustment" rows and feat rows (P6).
-- The adjustment may sit on any of its five owners: a value slot, a saving
-- throw, or a skill, speed or sense entry of the character.
ALTER TABLE characters ADD COLUMN imported boolean NOT NULL DEFAULT false;
UPDATE characters c SET imported = true
WHERE c.proficiency_bonus IS NOT NULL
   OR EXISTS (SELECT 1 FROM character_value_modifications m
              WHERE m.character_id = c.id AND m.label = 'Imported adjustment')
   OR EXISTS (SELECT 1 FROM saving_throw_modifications m
              WHERE m.character_id = c.id AND m.label = 'Imported adjustment')
   OR EXISTS (SELECT 1 FROM skill_modifications m
              JOIN character_skills s ON s.id = m.character_skill_id
              WHERE s.character_id = c.id AND m.label = 'Imported adjustment')
   OR EXISTS (SELECT 1 FROM speed_modifications m
              JOIN speed_entries e ON e.id = m.speed_entry_id
              WHERE e.character_id = c.id AND m.label = 'Imported adjustment')
   OR EXISTS (SELECT 1 FROM sense_modifications m
              JOIN sense_entries e ON e.id = m.sense_entry_id
              WHERE e.character_id = c.id AND m.label = 'Imported adjustment')
   OR EXISTS (SELECT 1 FROM character_feats f WHERE f.character_id = c.id);
