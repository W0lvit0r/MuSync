-- MUSYNC-217: a global (campaign_id NULL) catalog item for every base armor and
-- base weapon, named exactly like D&D Beyond (ArmorType/WeaponType display
-- names) so the character import can match them. Every value is copied from
-- the base tables (V5/V6). The weapons' attack Actions are created by the
-- startup backfill (MUSYNC-230).
CREATE TEMPORARY TABLE seed_item_names (
    kind varchar(10) NOT NULL,
    type_name varchar(255) NOT NULL,
    item_name varchar(255) NOT NULL
) ON COMMIT DROP;

INSERT INTO seed_item_names (kind, type_name, item_name) VALUES
    ('ARMOR', 'PADDED', 'Padded'),
    ('ARMOR', 'LEATHER', 'Leather'),
    ('ARMOR', 'STUDDED_LEATHER', 'Studded Leather'),
    ('ARMOR', 'HIDE', 'Hide'),
    ('ARMOR', 'CHAIN_SHIRT', 'Chain Shirt'),
    ('ARMOR', 'SCALE_MAIL', 'Scale Mail'),
    ('ARMOR', 'BREASTPLATE', 'Breastplate'),
    ('ARMOR', 'HALF_PLATE', 'Half Plate'),
    ('ARMOR', 'RING_MAIL', 'Ring Mail'),
    ('ARMOR', 'CHAIN_MAIL', 'Chain Mail'),
    ('ARMOR', 'SPLINT', 'Splint'),
    ('ARMOR', 'PLATE', 'Plate'),
    ('WEAPON', 'CLUB', 'Club'),
    ('WEAPON', 'DAGGER', 'Dagger'),
    ('WEAPON', 'GREATCLUB', 'Greatclub'),
    ('WEAPON', 'HANDAXE', 'Handaxe'),
    ('WEAPON', 'JAVELIN', 'Javelin'),
    ('WEAPON', 'LIGHT_HAMMER', 'Light Hammer'),
    ('WEAPON', 'MACE', 'Mace'),
    ('WEAPON', 'QUARTERSTAFF', 'Quarterstaff'),
    ('WEAPON', 'SICKLE', 'Sickle'),
    ('WEAPON', 'SPEAR', 'Spear'),
    ('WEAPON', 'CROSSBOW_LIGHT', 'Crossbow, Light'),
    ('WEAPON', 'DART', 'Dart'),
    ('WEAPON', 'SHORTBOW', 'Shortbow'),
    ('WEAPON', 'SLING', 'Sling'),
    ('WEAPON', 'BATTLEAXE', 'Battleaxe'),
    ('WEAPON', 'FLAIL', 'Flail'),
    ('WEAPON', 'GLAIVE', 'Glaive'),
    ('WEAPON', 'GREATAXE', 'Greataxe'),
    ('WEAPON', 'GREATSWORD', 'Greatsword'),
    ('WEAPON', 'HALBERD', 'Halberd'),
    ('WEAPON', 'LANCE', 'Lance'),
    ('WEAPON', 'LONGSWORD', 'Longsword'),
    ('WEAPON', 'MAUL', 'Maul'),
    ('WEAPON', 'MORNINGSTAR', 'Morningstar'),
    ('WEAPON', 'PIKE', 'Pike'),
    ('WEAPON', 'RAPIER', 'Rapier'),
    ('WEAPON', 'SCIMITAR', 'Scimitar'),
    ('WEAPON', 'SHORTSWORD', 'Shortsword'),
    ('WEAPON', 'TRIDENT', 'Trident'),
    ('WEAPON', 'WAR_PICK', 'War Pick'),
    ('WEAPON', 'WARHAMMER', 'Warhammer'),
    ('WEAPON', 'WHIP', 'Whip'),
    ('WEAPON', 'BLOWGUN', 'Blowgun'),
    ('WEAPON', 'CROSSBOW_HAND', 'Crossbow, Hand'),
    ('WEAPON', 'CROSSBOW_HEAVY', 'Crossbow, Heavy'),
    ('WEAPON', 'LONGBOW', 'Longbow'),
    ('WEAPON', 'NET', 'Net');

-- Armor
INSERT INTO catalog_items (name, category, item_type, rarity, weight, value_gp, attunable, campaign_id)
SELECT n.item_name, 'ARMOR', NULL, 'COMMON', b.weight, b.value_gp, false, NULL
FROM base_armors b
JOIN seed_item_names n ON n.kind = 'ARMOR' AND n.type_name = b.armor_type;

INSERT INTO item_armor_stats
    (catalog_item_id, base_armor_id, base_ac, ability, max_ability_bonus, flat_bonus, str_requirement, stealth_disadvantage)
SELECT c.id, b.id, b.base_ac, b.ability, b.max_ability_bonus, b.flat_bonus, b.str_requirement, b.stealth_disadvantage
FROM base_armors b
JOIN seed_item_names n ON n.kind = 'ARMOR' AND n.type_name = b.armor_type
JOIN catalog_items c ON c.name = n.item_name AND c.category = 'ARMOR' AND c.campaign_id IS NULL;

-- Weapons
INSERT INTO catalog_items (name, category, item_type, rarity, weight, value_gp, attunable, campaign_id)
SELECT n.item_name, 'WEAPON', NULL, 'COMMON', w.weight, w.value_gp, false, NULL
FROM base_weapons w
JOIN seed_item_names n ON n.kind = 'WEAPON' AND n.type_name = w.weapon_type;

INSERT INTO item_weapon_stats
    (catalog_item_id, base_weapon_id, attack_ability, attack_modifier, normal_range, long_range, versatile_die, versatile_amount)
SELECT c.id, w.id, CASE WHEN w.ranged THEN 'DEX' ELSE 'STR' END, 0,
       w.normal_range, w.long_range, w.versatile_die, w.versatile_amount
FROM base_weapons w
JOIN seed_item_names n ON n.kind = 'WEAPON' AND n.type_name = w.weapon_type
JOIN catalog_items c ON c.name = n.item_name AND c.category = 'WEAPON' AND c.campaign_id IS NULL;

-- item_weapon_stats only contains the rows inserted above at this point
-- (the table was created empty by V7 and the app doesn't run between scripts).
INSERT INTO item_weapon_properties (catalog_item_id, property)
SELECT s.catalog_item_id, p.property
FROM item_weapon_stats s
JOIN base_weapon_properties p ON p.base_weapon_id = s.base_weapon_id;

INSERT INTO item_weapon_damages (catalog_item_id, position, die, amount, base_damage, damage_type)
SELECT s.catalog_item_id, 0, w.damage_die, w.damage_amount, w.damage_flat, w.damage_type
FROM item_weapon_stats s
JOIN base_weapons w ON w.id = s.base_weapon_id
WHERE w.damage_type IS NOT NULL;
