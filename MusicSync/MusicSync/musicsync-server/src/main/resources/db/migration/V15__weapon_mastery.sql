-- BE-2: weapon mastery. Fixed per weapon type on the global base weapons;
-- an item's weapon stats copy it and may override it. Nullable throughout:
-- the Net is not a weapon in the 2024 table and has no mastery.
ALTER TABLE base_weapons ADD COLUMN mastery VARCHAR(255);
ALTER TABLE base_weapons ADD CONSTRAINT base_weapons_mastery_check
    CHECK (mastery IN ('CLEAVE', 'GRAZE', 'NICK', 'PUSH', 'SAP', 'SLOW', 'TOPPLE', 'VEX'));

ALTER TABLE item_weapon_stats ADD COLUMN mastery VARCHAR(255);
ALTER TABLE item_weapon_stats ADD CONSTRAINT item_weapon_stats_mastery_check
    CHECK (mastery IN ('CLEAVE', 'GRAZE', 'NICK', 'PUSH', 'SAP', 'SLOW', 'TOPPLE', 'VEX'));

UPDATE base_weapons SET mastery = 'NICK'
    WHERE weapon_type IN ('DAGGER', 'LIGHT_HAMMER', 'SICKLE', 'SCIMITAR');
UPDATE base_weapons SET mastery = 'SAP'
    WHERE weapon_type IN ('MACE', 'SPEAR', 'FLAIL', 'LONGSWORD', 'MORNINGSTAR', 'WAR_PICK');
UPDATE base_weapons SET mastery = 'SLOW'
    WHERE weapon_type IN ('CLUB', 'JAVELIN', 'CROSSBOW_LIGHT', 'SLING', 'LONGBOW', 'WHIP');
UPDATE base_weapons SET mastery = 'PUSH'
    WHERE weapon_type IN ('GREATCLUB', 'PIKE', 'WARHAMMER', 'CROSSBOW_HEAVY');
UPDATE base_weapons SET mastery = 'TOPPLE'
    WHERE weapon_type IN ('QUARTERSTAFF', 'BATTLEAXE', 'LANCE', 'MAUL', 'TRIDENT');
UPDATE base_weapons SET mastery = 'VEX'
    WHERE weapon_type IN ('HANDAXE', 'DART', 'SHORTBOW', 'RAPIER', 'SHORTSWORD', 'BLOWGUN', 'CROSSBOW_HAND');
UPDATE base_weapons SET mastery = 'GRAZE'
    WHERE weapon_type IN ('GLAIVE', 'GREATSWORD');
UPDATE base_weapons SET mastery = 'CLEAVE'
    WHERE weapon_type IN ('GREATAXE', 'HALBERD');
-- NET keeps NULL on purpose.
