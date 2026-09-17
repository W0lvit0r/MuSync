-- MUSYNC-225: user-based inventory rows move to the user's oldest character
-- (lowest id) in the same campaign. If the user has several characters there,
-- that character is flagged for manual review. Users without a character in
-- the campaign and Party Inventory rows (user_id 0) are left as they are.
WITH oldest AS (
    SELECT campaign_id, owner_id, MIN(id) AS character_id, COUNT(*) AS character_count
    FROM characters
    GROUP BY campaign_id, owner_id
), moved AS (
    UPDATE inventory_items i
    SET character_id = o.character_id
    FROM oldest o
    WHERE i.user_id <> 0
      AND i.character_id IS NULL
      AND i.campaign_id = o.campaign_id
      AND i.user_id = o.owner_id
    RETURNING o.character_id, o.character_count
)
UPDATE characters c
SET manual_review = true,
    manual_review_reason = CASE
        WHEN c.manual_review_reason IS NULL OR c.manual_review_reason = ''
            THEN 'Inventory was migrated from the user to this character — check whether items belong to another character.'
        ELSE c.manual_review_reason
            || '; Inventory was migrated from the user to this character — check whether items belong to another character.'
    END
WHERE c.id IN (SELECT character_id FROM moved WHERE character_count > 1);
