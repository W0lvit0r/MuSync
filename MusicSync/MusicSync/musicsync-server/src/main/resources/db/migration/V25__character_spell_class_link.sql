-- Links a prepared/known spell to the class entry it was prepared through,
-- so a Cleric 3 / Wizard 3 can show two different save DCs and attack
-- bonuses (one spell_classes row per class entry) for the same spell
-- instead of one shared, ambiguous value. Nullable: rows written before
-- this column existed, and any row this migration's backfill below can't
-- confidently assign, keep a null class link, which renders as no DC
-- rather than a guessed one. ON DELETE SET NULL, matching V17's
-- character_classes link: deleting a class entry (e.g. a DM removing a
-- multiclass level) should not fail, and should not destroy the
-- character_spells row's known/prepared state -- it should just lose its
-- class association, same as V17's campaignClass link.
ALTER TABLE character_spells ADD COLUMN character_class_id BIGINT
    REFERENCES character_classes (id) ON DELETE SET NULL;

-- Widened from (character_id, spell_id): a Cleric/Wizard may legitimately
-- prepare the same spell through both classes, as two rows with two DCs
-- counting against two budgets. The frontend warns before creating the
-- second row; the backend permits it. Dropped and recreated rather than
-- altered in place -- Postgres has no ALTER ... ADD COLUMN TO CONSTRAINT.
--
-- NULL-duplicate gap, addressed explicitly rather than left implicit:
-- Postgres treats NULLs as distinct in a unique index, so this constraint
-- does NOT stop two rows sharing (character_id, spell_id) that both have a
-- null character_class_id. Decided this does not need preventing here: a
-- null-class row already means "known/prepared, DC unknown" -- exactly the
-- steady-state shape for a known-caster (Sorcerer, Warlock) who has no
-- class link to begin with -- so a second such row isn't a new kind of
-- corruption, just a duplicate of an already-ambiguous state. The service
-- layer's only write paths are the PUT upsert (prepareCharacterSpell),
-- which always supplies a classId validated against the character's own
-- class entries and so can never itself produce a null-class row, and the
-- older POST add, which still permits classId-less rows for known-casters
-- by design. Only a pre-existing row this migration's backfill leaves null,
-- or a future direct write outside the service layer, could ever collide.
-- Closing the gap would need either a partial unique index on
-- (character_id, spell_id) WHERE character_class_id IS NULL, or making the
-- column NOT NULL with a sentinel -- both are out of scope for this task
-- and are left as a follow-up if duplicate null-class rows prove to matter
-- in practice.
ALTER TABLE character_spells DROP CONSTRAINT ukeke7ohcbx7hejsve05pkd1shg;
ALTER TABLE character_spells ADD CONSTRAINT character_spells_character_spell_class_key
    UNIQUE (character_id, spell_id, character_class_id);

-- Back-fill: a pre-existing character_spells row can only be confidently
-- assigned to a class when the character has exactly one spellcasting
-- class entry -- one character_classes row with at least one spell_classes
-- child (the DC/attack-bonus data a "spellcasting class entry" means here;
-- see Class.spellcasting). A multiclass character with two or more such
-- entries is left null rather than guessed at: a wrong class means a wrong
-- save DC shown on a player's sheet, which is worse than showing none.
UPDATE character_spells cs
SET character_class_id = single_caster.class_id
FROM (
    SELECT cc.character_id AS character_id, MIN(cc.id) AS class_id
    FROM character_classes cc
    WHERE EXISTS (
        SELECT 1 FROM spell_classes spc WHERE spc.character_class_id = cc.id
    )
    GROUP BY cc.character_id
    HAVING COUNT(*) = 1
) single_caster
WHERE cs.character_id = single_caster.character_id
  AND cs.character_class_id IS NULL;
