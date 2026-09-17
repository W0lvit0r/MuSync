-- MUSYNC-188: the old category values become item_type, and category now
-- says GENERAL_ITEM / ARMOR / WEAPON. Every existing row is a general item.
-- The old check constraint only allows the old values, so it goes first.
ALTER TABLE catalog_items DROP CONSTRAINT IF EXISTS catalog_items_category_check;

ALTER TABLE catalog_items ADD COLUMN item_type varchar(255);

UPDATE catalog_items SET item_type = category, category = 'GENERAL_ITEM';

ALTER TABLE catalog_items ADD CONSTRAINT catalog_items_category_check
    CHECK (category IN ('GENERAL_ITEM', 'ARMOR', 'WEAPON'));
ALTER TABLE catalog_items ADD CONSTRAINT catalog_items_item_type_check
    CHECK (item_type IN ('GEAR', 'MAGIC_ITEMS', 'SPELLSCROLLS', 'INGREDIENTS', 'MISC'));

-- rarity was free text ("Common", "Very Rare", ...). Same rule as
-- Rarity.fromLabel: trim, spaces to underscores, ignore case; anything
-- unrecognized, including NULL, becomes UNKNOWN.
UPDATE catalog_items SET rarity = CASE
    WHEN upper(replace(trim(rarity), ' ', '_')) IN
         ('COMMON', 'UNCOMMON', 'RARE', 'VERY_RARE', 'LEGENDARY', 'ARTIFACT', 'UNKNOWN', 'VARIES')
        THEN upper(replace(trim(rarity), ' ', '_'))
    ELSE 'UNKNOWN'
END;

ALTER TABLE catalog_items ADD CONSTRAINT catalog_items_rarity_check
    CHECK (rarity IN ('COMMON', 'UNCOMMON', 'RARE', 'VERY_RARE', 'LEGENDARY', 'ARTIFACT', 'UNKNOWN', 'VARIES'));
