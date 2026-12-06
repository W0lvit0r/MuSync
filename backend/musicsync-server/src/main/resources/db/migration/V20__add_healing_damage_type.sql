-- Add HEALING as a valid damage type. HEALING is a member of the DamageTypes
-- enum and must be reflected in all CHECK constraints on damage_type columns
-- across the schema. This is a forward migration to add the value without
-- modifying existing applied migrations (which would break Flyway's checksum
-- validation).

-- damages table: update constraint to include HEALING
ALTER TABLE damages DROP CONSTRAINT damages_damage_type_check;
ALTER TABLE damages ADD CONSTRAINT damages_damage_type_check CHECK (((damage_type)::text = ANY ((ARRAY['ACID'::character varying, 'BLUDGEONING'::character varying, 'COLD'::character varying, 'FIRE'::character varying, 'FORCE'::character varying, 'LIGHTNING'::character varying, 'NECROTIC'::character varying, 'PIERCING'::character varying, 'POISON'::character varying, 'PSYCHIC'::character varying, 'RADIANT'::character varying, 'SLASHING'::character varying, 'THUNDER'::character varying, 'HEALING'::character varying])::text[])));

-- base_weapons table: update constraint to include HEALING
ALTER TABLE base_weapons DROP CONSTRAINT base_weapons_damage_type_check;
ALTER TABLE base_weapons ADD CONSTRAINT base_weapons_damage_type_check CHECK (damage_type IN (
    'ACID', 'BLUDGEONING', 'COLD', 'FIRE', 'FORCE', 'LIGHTNING', 'NECROTIC',
    'PIERCING', 'POISON', 'PSYCHIC', 'RADIANT', 'SLASHING', 'THUNDER', 'HEALING'));

-- item_weapon_damages table: update constraint to include HEALING
ALTER TABLE item_weapon_damages DROP CONSTRAINT item_weapon_damages_damage_type_check;
ALTER TABLE item_weapon_damages ADD CONSTRAINT item_weapon_damages_damage_type_check CHECK (damage_type IN (
    'ACID', 'BLUDGEONING', 'COLD', 'FIRE', 'FORCE', 'LIGHTNING', 'NECROTIC',
    'PIERCING', 'POISON', 'PSYCHIC', 'RADIANT', 'SLASHING', 'THUNDER', 'HEALING'));
