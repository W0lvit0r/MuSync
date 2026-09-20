-- MUSYNC-210: value (gold), attunability and armor/weapon stats for catalog items.
-- Stats rows share the catalog item's id and disappear with it.
ALTER TABLE catalog_items ALTER COLUMN description TYPE text;
ALTER TABLE catalog_items ADD COLUMN value_gp numeric(10, 2);
ALTER TABLE catalog_items ADD COLUMN attunable boolean NOT NULL DEFAULT false;

CREATE TABLE item_armor_stats (
    catalog_item_id bigint PRIMARY KEY REFERENCES catalog_items (id) ON DELETE CASCADE,
    base_armor_id bigint NOT NULL REFERENCES base_armors (id),
    base_ac integer NOT NULL,
    ability varchar(255),
    max_ability_bonus integer,
    flat_bonus integer NOT NULL,
    str_requirement integer,
    stealth_disadvantage boolean NOT NULL,
    CONSTRAINT item_armor_stats_ability_check CHECK (ability IN ('STR', 'DEX', 'CON', 'INT', 'WIS', 'CHA'))
);

CREATE TABLE item_weapon_stats (
    catalog_item_id bigint PRIMARY KEY REFERENCES catalog_items (id) ON DELETE CASCADE,
    base_weapon_id bigint NOT NULL REFERENCES base_weapons (id),
    attack_ability varchar(255) NOT NULL,
    attack_modifier integer NOT NULL,
    normal_range integer,
    long_range integer,
    versatile_die varchar(255),
    versatile_amount integer,
    CONSTRAINT item_weapon_stats_attack_ability_check CHECK (attack_ability IN ('STR', 'DEX', 'CON', 'INT', 'WIS', 'CHA')),
    CONSTRAINT item_weapon_stats_versatile_die_check CHECK (versatile_die IN ('NONE', 'D4', 'D6', 'D8', 'D10', 'D12', 'D20'))
);

CREATE TABLE item_weapon_properties (
    catalog_item_id bigint NOT NULL REFERENCES item_weapon_stats (catalog_item_id) ON DELETE CASCADE,
    property varchar(255) NOT NULL,
    PRIMARY KEY (catalog_item_id, property),
    CONSTRAINT item_weapon_properties_property_check CHECK (property IN (
        'AMMUNITION', 'FINESSE', 'HEAVY', 'LIGHT', 'LOADING', 'REACH', 'SPECIAL', 'THROWN', 'TWO_HANDED', 'VERSATILE'))
);

CREATE TABLE item_weapon_damages (
    catalog_item_id bigint NOT NULL REFERENCES item_weapon_stats (catalog_item_id) ON DELETE CASCADE,
    position integer NOT NULL,
    die varchar(255) NOT NULL,
    amount integer NOT NULL,
    base_damage integer,
    damage_type varchar(255) NOT NULL,
    PRIMARY KEY (catalog_item_id, position),
    CONSTRAINT item_weapon_damages_die_check CHECK (die IN ('NONE', 'D4', 'D6', 'D8', 'D10', 'D12', 'D20')),
    CONSTRAINT item_weapon_damages_damage_type_check CHECK (damage_type IN (
        'ACID', 'BLUDGEONING', 'COLD', 'FIRE', 'FORCE', 'LIGHTNING', 'NECROTIC',
        'PIERCING', 'POISON', 'PSYCHIC', 'RADIANT', 'SLASHING', 'THUNDER', 'HEALING'))
);
