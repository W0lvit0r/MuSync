-- V28: merge class_definitions into classes (class-model-merge epic, D1-D9).
-- A class is global (campaign_id NULL, seeded SRD, source_key set) or
-- homebrew (campaign_id set). Both carry hit die, main abilities, caster
-- progression and spell budgets. character_classes keeps one link
-- (class_id); spell lists get one class table. Forward-only: every row of
-- class_definitions becomes a global classes row and the old tables are
-- dropped at the end.

-- 0. Pre-checks. A classes row that already has no campaign would silently
-- become a global class, and duplicate definition names would break the
-- global-name index. Both need a human, so stop.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM classes WHERE campaign_id IS NULL) THEN
        RAISE EXCEPTION 'V28: % classes row(s) have campaign_id NULL and would become global classes; fix them by hand first',
            (SELECT count(*) FROM classes WHERE campaign_id IS NULL);
    END IF;
    IF EXISTS (SELECT 1 FROM class_definitions GROUP BY lower(trim(name)) HAVING count(*) > 1) THEN
        RAISE EXCEPTION 'V28: class_definitions has duplicate names; fix them by hand first';
    END IF;
END $$;

-- 1. Rules columns on classes. legacy_definition_id maps old ids to new
-- rows during this script and is dropped at the end.
ALTER TABLE classes ADD COLUMN hit_die VARCHAR(255);
ALTER TABLE classes ADD CONSTRAINT classes_hit_die_check
    CHECK (hit_die IN ('D4', 'D6', 'D8', 'D10', 'D12', 'D20'));
ALTER TABLE classes ADD COLUMN source_key VARCHAR(64);
ALTER TABLE classes ADD COLUMN replaces_class_id BIGINT REFERENCES classes (id);
ALTER TABLE classes ADD COLUMN legacy_definition_id BIGINT;

CREATE TABLE class_main_abilities
(
    class_id      BIGINT  NOT NULL REFERENCES classes (id),
    ability       VARCHAR(255),
    ability_order INTEGER NOT NULL,
    PRIMARY KEY (class_id, ability_order),
    CONSTRAINT class_main_abilities_ability_check
        CHECK (ability IN ('STR', 'DEX', 'CON', 'INT', 'WIS', 'CHA'))
);

-- 2. One global row per definition. source_key is the lower-cased name
-- (e.g. 'cleric'), matching GlobalClassSeeder's keys.
INSERT INTO classes (campaign_id, name, hit_die, caster_progression, source_key, legacy_definition_id)
SELECT NULL, trim(name), hit_die, caster_progression, lower(trim(name)), id
FROM class_definitions;

INSERT INTO class_main_abilities (class_id, ability, ability_order)
SELECT c.id, a.ability, a.ability_order
FROM class_definition_main_abilities a
JOIN classes c ON c.legacy_definition_id = a.class_definition_id;

-- 3. Budgets point at classes.
ALTER TABLE class_spell_budgets ADD COLUMN class_id BIGINT REFERENCES classes (id);
UPDATE class_spell_budgets b SET class_id = c.id
FROM classes c WHERE c.legacy_definition_id = b.class_definition_id;
ALTER TABLE class_spell_budgets ALTER COLUMN class_id SET NOT NULL;
ALTER TABLE class_spell_budgets DROP CONSTRAINT class_spell_budgets_definition_level_unique;
ALTER TABLE class_spell_budgets DROP COLUMN class_definition_id;
ALTER TABLE class_spell_budgets ADD CONSTRAINT class_spell_budgets_class_level_unique UNIQUE (class_id, class_level);

-- 4. Character class entries: one link. D2: an entry with both links
-- already has class_id (the campaign class) and keeps it. An entry with
-- only the definition link gets the matching global. D5: an entry with no
-- link is resolved by name against globals; the rest stay unlinked.
UPDATE character_classes cc SET class_id = c.id
FROM classes c
WHERE cc.class_id IS NULL
  AND cc.class_definition_id IS NOT NULL
  AND c.legacy_definition_id = cc.class_definition_id;

UPDATE character_classes cc SET class_id = g.id
FROM classes g
WHERE cc.class_id IS NULL
  AND cc.name IS NOT NULL
  AND g.campaign_id IS NULL
  AND lower(trim(g.name)) = lower(trim(cc.name));

DO $$
BEGIN
    RAISE NOTICE 'V28: % character class entr(y/ies) left unlinked',
        (SELECT count(*) FROM character_classes WHERE class_id IS NULL);
END $$;

ALTER TABLE character_classes DROP COLUMN class_definition_id;
-- D6: deleting a class that characters use is blocked, not silently nulled.
ALTER TABLE character_classes DROP CONSTRAINT character_classes_class_id_fkey;
ALTER TABLE character_classes ADD CONSTRAINT character_classes_class_id_fkey
    FOREIGN KEY (class_id) REFERENCES classes (id) ON DELETE RESTRICT;
CREATE INDEX character_classes_class_id_idx ON character_classes (class_id);

-- 5. Spell lists: one class table. UNION drops duplicate rows (the old
-- tables had no primary key).
CREATE TABLE spell_list_classes
(
    spell_list_id BIGINT NOT NULL REFERENCES spell_lists (id),
    class_id      BIGINT NOT NULL REFERENCES classes (id),
    PRIMARY KEY (spell_list_id, class_id)
);
INSERT INTO spell_list_classes (spell_list_id, class_id)
SELECT g.spell_list_id, c.id
FROM spell_list_global_classes g
JOIN classes c ON c.legacy_definition_id = g.class_definition_id
UNION
SELECT h.spell_list_id, h.character_class_id
FROM spell_list_homebrew_classes h;
DROP TABLE spell_list_global_classes;
DROP TABLE spell_list_homebrew_classes;

-- 6. Names. D1 + D3: a homebrew class named like a global one becomes
-- "<Name> (Homebrew)" -- or "(Homebrew 2)", "(Homebrew 3)" if taken in its
-- campaign -- copies the global's rules and budgets so linked characters
-- keep their counters, and replaces the global unless another class in the
-- campaign already does. caster_progression keeps the global's value when
-- set: CasterProgressionResolver preferred it for dual-linked entries.
-- Then same-campaign duplicates: the oldest keeps the name, the rest get
-- "(2)", "(3)".
DO $$
DECLARE
    r         RECORD;
    candidate TEXT;
    n         INT;
BEGIN
    FOR r IN
        SELECT h.id, h.campaign_id, trim(h.name) AS base_name, g.id AS global_id
        FROM classes h
        JOIN classes g ON g.campaign_id IS NULL AND lower(trim(g.name)) = lower(trim(h.name))
        WHERE h.campaign_id IS NOT NULL
        ORDER BY h.id
    LOOP
        n := 1;
        candidate := r.base_name || ' (Homebrew)';
        WHILE EXISTS (SELECT 1 FROM classes c
                      WHERE c.id <> r.id
                        AND (c.campaign_id IS NULL OR c.campaign_id = r.campaign_id)
                        AND lower(trim(c.name)) = lower(candidate)) LOOP
            n := n + 1;
            candidate := r.base_name || ' (Homebrew ' || n || ')';
        END LOOP;

        UPDATE classes h
        SET name               = candidate,
            hit_die            = g.hit_die,
            caster_progression = COALESCE(g.caster_progression, h.caster_progression),
            replaces_class_id  = CASE
                WHEN EXISTS (SELECT 1 FROM classes o
                             WHERE o.campaign_id = r.campaign_id AND o.replaces_class_id = r.global_id)
                THEN NULL ELSE r.global_id END
        FROM classes g
        WHERE h.id = r.id AND g.id = r.global_id;

        DELETE FROM class_main_abilities WHERE class_id = r.id;
        INSERT INTO class_main_abilities (class_id, ability, ability_order)
        SELECT r.id, ability, ability_order FROM class_main_abilities WHERE class_id = r.global_id;

        INSERT INTO class_spell_budgets (class_id, class_level, cantrips_known, spells_known)
        SELECT r.id, class_level, cantrips_known, spells_known
        FROM class_spell_budgets WHERE class_id = r.global_id;
    END LOOP;

    FOR r IN
        SELECT h.id, h.campaign_id, trim(h.name) AS base_name
        FROM classes h
        WHERE h.campaign_id IS NOT NULL
          AND EXISTS (SELECT 1 FROM classes o
                      WHERE o.campaign_id = h.campaign_id
                        AND o.id < h.id
                        AND lower(trim(o.name)) = lower(trim(h.name)))
        ORDER BY h.id
    LOOP
        n := 2;
        candidate := r.base_name || ' (2)';
        WHILE EXISTS (SELECT 1 FROM classes c
                      WHERE c.id <> r.id
                        AND (c.campaign_id IS NULL OR c.campaign_id = r.campaign_id)
                        AND lower(trim(c.name)) = lower(candidate)) LOOP
            n := n + 1;
            candidate := r.base_name || ' (' || n || ')';
        END LOOP;
        UPDATE classes SET name = candidate WHERE id = r.id;
    END LOOP;
END $$;

-- 7. Constraints. The cross rule (a homebrew name may not equal a global
-- name) is a service check; these cover everything an index can.
CREATE UNIQUE INDEX classes_global_name_key ON classes (lower(trim(name))) WHERE campaign_id IS NULL;
CREATE UNIQUE INDEX classes_campaign_name_key ON classes (campaign_id, lower(trim(name))) WHERE campaign_id IS NOT NULL;
CREATE UNIQUE INDEX classes_campaign_replaces_key ON classes (campaign_id, replaces_class_id) WHERE replaces_class_id IS NOT NULL;
CREATE UNIQUE INDEX classes_source_key_key ON classes (source_key) WHERE source_key IS NOT NULL;
ALTER TABLE classes ADD CONSTRAINT classes_replaces_needs_campaign
    CHECK (replaces_class_id IS NULL OR campaign_id IS NOT NULL);

-- 8. Drop the old model.
ALTER TABLE classes DROP COLUMN legacy_definition_id;
DROP TABLE class_definition_main_abilities;
DROP TABLE class_definitions;
