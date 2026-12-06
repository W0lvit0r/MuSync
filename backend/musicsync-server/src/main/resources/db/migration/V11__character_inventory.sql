-- MUSYNC-224: inventory rows belong to a character (party rows: user_id 0,
-- no character). stackable = the item was not attunable when the row was
-- created; attunable items are held one row per copy.
ALTER TABLE inventory_items ADD COLUMN character_id bigint REFERENCES characters (id) ON DELETE CASCADE;
ALTER TABLE inventory_items ADD COLUMN attuned boolean NOT NULL DEFAULT false;
ALTER TABLE inventory_items ADD COLUMN stackable boolean NOT NULL DEFAULT true;

-- The old (campaign, user, item) uniqueness would forbid two characters of one
-- user holding the same item, and several copies of an attunable item.
ALTER TABLE inventory_items DROP CONSTRAINT IF EXISTS ukouy140ef04vddu19v5fgabtb5;

-- One stack per character and item. Party rows and rows of users without a
-- character have no character_id and get their own index (a unique index
-- containing a NULL character_id would never conflict).
CREATE UNIQUE INDEX inventory_items_character_stack_key
    ON inventory_items (character_id, catalog_item_id)
    WHERE stackable AND character_id IS NOT NULL;
CREATE UNIQUE INDEX inventory_items_owner_stack_key
    ON inventory_items (campaign_id, user_id, catalog_item_id)
    WHERE stackable AND character_id IS NULL;

ALTER TABLE inventory_items ADD CONSTRAINT inventory_items_copy_holds_one
    CHECK (stackable OR quantity = 1);
ALTER TABLE inventory_items ADD CONSTRAINT inventory_items_attuned_needs_character
    CHECK (NOT attuned OR character_id IS NOT NULL);
