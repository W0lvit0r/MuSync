-- MUSYNC-207: SRD 5.1 armor. Shield is deferred and not seeded.
-- ability NULL = NONE (heavy armor), max_ability_bonus NULL = no cap.
INSERT INTO base_armors
    (armor_type, classification, base_ac, ability, max_ability_bonus, flat_bonus, str_requirement, stealth_disadvantage, weight, value_gp)
VALUES
    ('PADDED',          'LIGHT',  11, 'DEX', NULL, 0, NULL, true,   8,    5.00),
    ('LEATHER',         'LIGHT',  11, 'DEX', NULL, 0, NULL, false, 10,   10.00),
    ('STUDDED_LEATHER', 'LIGHT',  12, 'DEX', NULL, 0, NULL, false, 13,   45.00),
    ('HIDE',            'MEDIUM', 12, 'DEX', 2,    0, NULL, false, 12,   10.00),
    ('CHAIN_SHIRT',     'MEDIUM', 13, 'DEX', 2,    0, NULL, false, 20,   50.00),
    ('SCALE_MAIL',      'MEDIUM', 14, 'DEX', 2,    0, NULL, true,  45,   50.00),
    ('BREASTPLATE',     'MEDIUM', 14, 'DEX', 2,    0, NULL, false, 20,  400.00),
    ('HALF_PLATE',      'MEDIUM', 15, 'DEX', 2,    0, NULL, true,  40,  750.00),
    ('RING_MAIL',       'HEAVY',  14, NULL,  NULL, 0, NULL, true,  40,   30.00),
    ('CHAIN_MAIL',      'HEAVY',  16, NULL,  NULL, 0, 13,   true,  55,   75.00),
    ('SPLINT',          'HEAVY',  17, NULL,  NULL, 0, 15,   true,  60,  200.00),
    ('PLATE',           'HEAVY',  18, NULL,  NULL, 0, 15,   true,  65, 1500.00);
