-- MUSYNC-208: SRD 5.1 weapons. Values in gold pieces (1 sp = 0.10, 1 cp = 0.01).
-- martial/ranged follow the SRD's four weapon tables; thrown melee weapons stay melee.
-- Blowgun: die NONE + flat 1. Net: no damage (damage_type NULL).
INSERT INTO base_weapons
    (weapon_type, martial, ranged, damage_die, damage_amount, damage_flat, damage_type,
     normal_range, long_range, versatile_die, versatile_amount, weight, value_gp)
VALUES
    -- Simple melee
    ('CLUB',           false, false, 'D4',   1, NULL, 'BLUDGEONING', NULL, NULL, NULL,  NULL,  2,     0.10),
    ('DAGGER',         false, false, 'D4',   1, NULL, 'PIERCING',    20,   60,   NULL,  NULL,  1,     2.00),
    ('GREATCLUB',      false, false, 'D8',   1, NULL, 'BLUDGEONING', NULL, NULL, NULL,  NULL, 10,     0.20),
    ('HANDAXE',        false, false, 'D6',   1, NULL, 'SLASHING',    20,   60,   NULL,  NULL,  2,     5.00),
    ('JAVELIN',        false, false, 'D6',   1, NULL, 'PIERCING',    30,   120,  NULL,  NULL,  2,     0.50),
    ('LIGHT_HAMMER',   false, false, 'D4',   1, NULL, 'BLUDGEONING', 20,   60,   NULL,  NULL,  2,     2.00),
    ('MACE',           false, false, 'D6',   1, NULL, 'BLUDGEONING', NULL, NULL, NULL,  NULL,  4,     5.00),
    ('QUARTERSTAFF',   false, false, 'D6',   1, NULL, 'BLUDGEONING', NULL, NULL, 'D8',  1,     4,     0.20),
    ('SICKLE',         false, false, 'D4',   1, NULL, 'SLASHING',    NULL, NULL, NULL,  NULL,  2,     1.00),
    ('SPEAR',          false, false, 'D6',   1, NULL, 'PIERCING',    20,   60,   'D8',  1,     3,     1.00),
    -- Simple ranged
    ('CROSSBOW_LIGHT', false, true,  'D8',   1, NULL, 'PIERCING',    80,   320,  NULL,  NULL,  5,    25.00),
    ('DART',           false, true,  'D4',   1, NULL, 'PIERCING',    20,   60,   NULL,  NULL,  0.25,  0.05),
    ('SHORTBOW',       false, true,  'D6',   1, NULL, 'PIERCING',    80,   320,  NULL,  NULL,  2,    25.00),
    ('SLING',          false, true,  'D4',   1, NULL, 'BLUDGEONING', 30,   120,  NULL,  NULL,  0,     0.10),
    -- Martial melee
    ('BATTLEAXE',      true,  false, 'D8',   1, NULL, 'SLASHING',    NULL, NULL, 'D10', 1,     4,    10.00),
    ('FLAIL',          true,  false, 'D8',   1, NULL, 'BLUDGEONING', NULL, NULL, NULL,  NULL,  2,    10.00),
    ('GLAIVE',         true,  false, 'D10',  1, NULL, 'SLASHING',    NULL, NULL, NULL,  NULL,  6,    20.00),
    ('GREATAXE',       true,  false, 'D12',  1, NULL, 'SLASHING',    NULL, NULL, NULL,  NULL,  7,    30.00),
    ('GREATSWORD',     true,  false, 'D6',   2, NULL, 'SLASHING',    NULL, NULL, NULL,  NULL,  6,    50.00),
    ('HALBERD',        true,  false, 'D10',  1, NULL, 'SLASHING',    NULL, NULL, NULL,  NULL,  6,    20.00),
    ('LANCE',          true,  false, 'D12',  1, NULL, 'PIERCING',    NULL, NULL, NULL,  NULL,  6,    10.00),
    ('LONGSWORD',      true,  false, 'D8',   1, NULL, 'SLASHING',    NULL, NULL, 'D10', 1,     3,    15.00),
    ('MAUL',           true,  false, 'D6',   2, NULL, 'BLUDGEONING', NULL, NULL, NULL,  NULL, 10,    10.00),
    ('MORNINGSTAR',    true,  false, 'D8',   1, NULL, 'PIERCING',    NULL, NULL, NULL,  NULL,  4,    15.00),
    ('PIKE',           true,  false, 'D10',  1, NULL, 'PIERCING',    NULL, NULL, NULL,  NULL, 18,     5.00),
    ('RAPIER',         true,  false, 'D8',   1, NULL, 'PIERCING',    NULL, NULL, NULL,  NULL,  2,    25.00),
    ('SCIMITAR',       true,  false, 'D6',   1, NULL, 'SLASHING',    NULL, NULL, NULL,  NULL,  3,    25.00),
    ('SHORTSWORD',     true,  false, 'D6',   1, NULL, 'PIERCING',    NULL, NULL, NULL,  NULL,  2,    10.00),
    ('TRIDENT',        true,  false, 'D6',   1, NULL, 'PIERCING',    20,   60,   'D8',  1,     4,     5.00),
    ('WAR_PICK',       true,  false, 'D8',   1, NULL, 'PIERCING',    NULL, NULL, NULL,  NULL,  2,     5.00),
    ('WARHAMMER',      true,  false, 'D8',   1, NULL, 'BLUDGEONING', NULL, NULL, 'D10', 1,     2,    15.00),
    ('WHIP',           true,  false, 'D4',   1, NULL, 'SLASHING',    NULL, NULL, NULL,  NULL,  3,     2.00),
    -- Martial ranged
    ('BLOWGUN',        true,  true,  'NONE', 0, 1,    'PIERCING',    25,   100,  NULL,  NULL,  1,    10.00),
    ('CROSSBOW_HAND',  true,  true,  'D6',   1, NULL, 'PIERCING',    30,   120,  NULL,  NULL,  3,    75.00),
    ('CROSSBOW_HEAVY', true,  true,  'D10',  1, NULL, 'PIERCING',    100,  400,  NULL,  NULL, 18,    50.00),
    ('LONGBOW',        true,  true,  'D8',   1, NULL, 'PIERCING',    150,  600,  NULL,  NULL,  2,    50.00),
    ('NET',            true,  true,  'NONE', 0, NULL, NULL,          5,    15,   NULL,  NULL,  3,     1.00);

INSERT INTO base_weapon_properties (base_weapon_id, property)
SELECT w.id, p.property
FROM base_weapons w
JOIN (VALUES
    ('CLUB', 'LIGHT'),
    ('DAGGER', 'FINESSE'), ('DAGGER', 'LIGHT'), ('DAGGER', 'THROWN'),
    ('GREATCLUB', 'TWO_HANDED'),
    ('HANDAXE', 'LIGHT'), ('HANDAXE', 'THROWN'),
    ('JAVELIN', 'THROWN'),
    ('LIGHT_HAMMER', 'LIGHT'), ('LIGHT_HAMMER', 'THROWN'),
    ('QUARTERSTAFF', 'VERSATILE'),
    ('SICKLE', 'LIGHT'),
    ('SPEAR', 'THROWN'), ('SPEAR', 'VERSATILE'),
    ('CROSSBOW_LIGHT', 'AMMUNITION'), ('CROSSBOW_LIGHT', 'LOADING'), ('CROSSBOW_LIGHT', 'TWO_HANDED'),
    ('DART', 'FINESSE'), ('DART', 'THROWN'),
    ('SHORTBOW', 'AMMUNITION'), ('SHORTBOW', 'TWO_HANDED'),
    ('SLING', 'AMMUNITION'),
    ('BATTLEAXE', 'VERSATILE'),
    ('GLAIVE', 'HEAVY'), ('GLAIVE', 'REACH'), ('GLAIVE', 'TWO_HANDED'),
    ('GREATAXE', 'HEAVY'), ('GREATAXE', 'TWO_HANDED'),
    ('GREATSWORD', 'HEAVY'), ('GREATSWORD', 'TWO_HANDED'),
    ('HALBERD', 'HEAVY'), ('HALBERD', 'REACH'), ('HALBERD', 'TWO_HANDED'),
    ('LANCE', 'REACH'), ('LANCE', 'SPECIAL'),
    ('LONGSWORD', 'VERSATILE'),
    ('MAUL', 'HEAVY'), ('MAUL', 'TWO_HANDED'),
    ('PIKE', 'HEAVY'), ('PIKE', 'REACH'), ('PIKE', 'TWO_HANDED'),
    ('RAPIER', 'FINESSE'),
    ('SCIMITAR', 'FINESSE'), ('SCIMITAR', 'LIGHT'),
    ('SHORTSWORD', 'FINESSE'), ('SHORTSWORD', 'LIGHT'),
    ('TRIDENT', 'THROWN'), ('TRIDENT', 'VERSATILE'),
    ('WARHAMMER', 'VERSATILE'),
    ('WHIP', 'FINESSE'), ('WHIP', 'REACH'),
    ('BLOWGUN', 'AMMUNITION'), ('BLOWGUN', 'LOADING'),
    ('CROSSBOW_HAND', 'AMMUNITION'), ('CROSSBOW_HAND', 'LIGHT'), ('CROSSBOW_HAND', 'LOADING'),
    ('CROSSBOW_HEAVY', 'AMMUNITION'), ('CROSSBOW_HEAVY', 'HEAVY'), ('CROSSBOW_HEAVY', 'LOADING'), ('CROSSBOW_HEAVY', 'TWO_HANDED'),
    ('LONGBOW', 'AMMUNITION'), ('LONGBOW', 'HEAVY'), ('LONGBOW', 'TWO_HANDED'),
    ('NET', 'SPECIAL'), ('NET', 'THROWN')
) AS p (weapon_type, property) ON p.weapon_type = w.weapon_type;
