-- One seeded row per (class, class level): how many cantrips and spells a
-- class of that level knows, PHB/TCoE. ClassSpellBudgetSeeder populates it
-- for the nine caster classes (Bard, Cleric, Druid, Sorcerer, Warlock,
-- Wizard, Paladin, Ranger, Artificer); Barbarian, Fighter, Monk and Rogue
-- get no rows at all.
--
-- Both count columns are nullable, and null carries a real meaning rather
-- than being left unused:
--   cantrips_known is null only when no row was seeded for that class at
--   all (a homebrew class, or a genuine gap) -- the view must render that
--   as "unknown" ("- / -"), never as a guessed zero. Paladin and Ranger
--   really do get no cantrips, and that is seeded as an explicit 0, not
--   left null.
--   spells_known is null for every PREPARED caster (Cleric, Druid, Wizard,
--   Paladin, Artificer): those classes compute their spell budget from the
--   ability-modifier-plus-level formula (SpellBudgetCalculator) instead of
--   reading a table value. It is only populated for KNOWN casters (Bard,
--   Sorcerer, Ranger, Warlock).
CREATE TABLE class_spell_budgets
(
    id                   BIGSERIAL PRIMARY KEY,
    class_definition_id  BIGINT  NOT NULL REFERENCES class_definitions (id),
    class_level          INTEGER NOT NULL,
    cantrips_known       INTEGER,
    spells_known         INTEGER,
    CONSTRAINT class_spell_budgets_definition_level_unique UNIQUE (class_definition_id, class_level)
);
