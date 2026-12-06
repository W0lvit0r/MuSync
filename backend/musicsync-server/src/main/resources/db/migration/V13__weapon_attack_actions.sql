-- MUSYNC-229: attack modifier (stored only) and the marker for the attack
-- Action every weapon item owns.
ALTER TABLE actions ADD COLUMN attack_modifier integer;
ALTER TABLE actions ADD COLUMN weapon_attack boolean NOT NULL DEFAULT false;

CREATE UNIQUE INDEX actions_one_weapon_attack_per_item
    ON actions (catalog_item_id)
    WHERE weapon_attack;
ALTER TABLE actions ADD CONSTRAINT actions_weapon_attack_needs_item
    CHECK (NOT weapon_attack OR catalog_item_id IS NOT NULL);
