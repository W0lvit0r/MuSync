-- MUSYNC-220: Actions and Passives can be owned by a catalog item instead of
-- a class Feature. Deletes cascade through JPA (like feature-owned rows), so
-- the foreign keys are plain.
ALTER TABLE actions ADD COLUMN catalog_item_id bigint REFERENCES catalog_items (id);
ALTER TABLE actions ADD COLUMN requires_attunement boolean NOT NULL DEFAULT false;
ALTER TABLE passives ADD COLUMN catalog_item_id bigint REFERENCES catalog_items (id);
ALTER TABLE passives ADD COLUMN requires_attunement boolean NOT NULL DEFAULT false;

-- Safety nets for rules the services enforce. NOT VALID: rows written before
-- this script are not re-checked, new and updated rows are.
ALTER TABLE actions ADD CONSTRAINT actions_single_owner
    CHECK (num_nonnulls(feature_id, catalog_item_id) = 1) NOT VALID;
ALTER TABLE passives ADD CONSTRAINT passives_single_owner
    CHECK (num_nonnulls(feature_id, catalog_item_id) = 1) NOT VALID;
ALTER TABLE actions ADD CONSTRAINT actions_attunement_needs_item
    CHECK (NOT requires_attunement OR catalog_item_id IS NOT NULL);
ALTER TABLE passives ADD CONSTRAINT passives_attunement_needs_item
    CHECK (NOT requires_attunement OR catalog_item_id IS NOT NULL);
