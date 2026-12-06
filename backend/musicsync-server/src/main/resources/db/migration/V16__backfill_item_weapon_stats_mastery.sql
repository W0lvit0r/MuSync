-- BE-2 follow-up: one-time completion of V15's copy.
--
-- V15 seeded mastery on base_weapons but deliberately left item_weapon_stats
-- alone. That was fine for rows a DM had already customised, but every one
-- of the 37 seeded global WEAPON catalog items (V8) was inserted before the
-- mastery column existed, so its item_weapon_stats row is NULL and nothing
-- in the app will ever populate it -- V8 doesn't run again, and there is no
-- startup backfill for this column the way there is for attack Actions.
-- Without this, an ordinary Longsword or Dagger would show no mastery
-- forever.
--
-- This is a one-time completion of a copy that could not happen at seed
-- time, not an ongoing link between the two tables: after this runs,
-- base_weapons.mastery and item_weapon_stats.mastery are independent again,
-- exactly as V15 intended -- a DM (or homebrew item) is still free to
-- override or clear an item's mastery without affecting the base weapon.
UPDATE item_weapon_stats s
SET mastery = b.mastery
FROM base_weapons b
WHERE s.base_weapon_id = b.id
  AND s.mastery IS NULL;
