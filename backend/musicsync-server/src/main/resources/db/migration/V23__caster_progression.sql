-- Adds caster_progression to both class models: class_definitions (the
-- seeded SRD classes, matched by name at PDF import) and classes (the DM's
-- homebrew CharacterClass). A character's class entry links to either or
-- both, so CasterProgressionResolver needs the column on both to have any
-- chance of finding a caster's progression. Nullable on both: null means
-- "never set," which the resolver treats as NONE -- same "trust nothing you
-- haven't explicitly recorded" shape as V22's save_ability.
ALTER TABLE class_definitions ADD COLUMN caster_progression VARCHAR(255);
ALTER TABLE class_definitions ADD CONSTRAINT class_definitions_caster_progression_check
    CHECK (caster_progression IN ('NONE', 'FULL', 'HALF', 'HALF_UP', 'THIRD', 'PACT'));

ALTER TABLE classes ADD COLUMN caster_progression VARCHAR(255);
ALTER TABLE classes ADD CONSTRAINT classes_caster_progression_check
    CHECK (caster_progression IN ('NONE', 'FULL', 'HALF', 'HALF_UP', 'THIRD', 'PACT'));

-- One-time backfill for class_definitions. ClassDefinitionSeeder only
-- inserts into an empty table, so every environment that already holds the
-- 13 SRD rows (every deployed environment) would otherwise keep them all
-- null forever, and every character would read as a non-caster. Doing this
-- here rather than in the seeder means it runs exactly once, tracked by
-- Flyway like the rest of the schema, instead of re-checking 13 rows on
-- every application boot forever. The "AND caster_progression IS NULL"
-- guard means a value someone already set by hand is never overwritten.
-- classes (homebrew) gets no such backfill: those rows have no SRD name to
-- match against, and null already carries the correct default meaning
-- ("DM hasn't set this yet") for hand-authored classes.
UPDATE class_definitions SET caster_progression = 'HALF_UP' WHERE name = 'Artificer' AND caster_progression IS NULL;
UPDATE class_definitions SET caster_progression = 'NONE' WHERE name = 'Barbarian' AND caster_progression IS NULL;
UPDATE class_definitions SET caster_progression = 'FULL' WHERE name = 'Bard' AND caster_progression IS NULL;
UPDATE class_definitions SET caster_progression = 'FULL' WHERE name = 'Cleric' AND caster_progression IS NULL;
UPDATE class_definitions SET caster_progression = 'FULL' WHERE name = 'Druid' AND caster_progression IS NULL;
UPDATE class_definitions SET caster_progression = 'NONE' WHERE name = 'Fighter' AND caster_progression IS NULL;
UPDATE class_definitions SET caster_progression = 'NONE' WHERE name = 'Monk' AND caster_progression IS NULL;
UPDATE class_definitions SET caster_progression = 'HALF' WHERE name = 'Paladin' AND caster_progression IS NULL;
UPDATE class_definitions SET caster_progression = 'HALF' WHERE name = 'Ranger' AND caster_progression IS NULL;
UPDATE class_definitions SET caster_progression = 'NONE' WHERE name = 'Rogue' AND caster_progression IS NULL;
UPDATE class_definitions SET caster_progression = 'FULL' WHERE name = 'Sorcerer' AND caster_progression IS NULL;
UPDATE class_definitions SET caster_progression = 'PACT' WHERE name = 'Warlock' AND caster_progression IS NULL;
UPDATE class_definitions SET caster_progression = 'FULL' WHERE name = 'Wizard' AND caster_progression IS NULL;
