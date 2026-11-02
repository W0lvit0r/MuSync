-- V44: a row a background granted (Part C2) stands beside the character's own
-- stack of the same item, so its quantity stays "what is left" and a switch
-- removes only it. The one-stack rule of V11 keeps holding for every other row.
DROP INDEX inventory_items_character_stack_key;
CREATE UNIQUE INDEX inventory_items_character_stack_key
    ON inventory_items (character_id, catalog_item_id)
    WHERE stackable AND NOT from_background AND character_id IS NOT NULL;
