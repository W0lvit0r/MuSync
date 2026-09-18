-- BE-3: link a character's class entry to the campaign class that owns the
-- Features. Both nullable: most characters resolve to no campaign class,
-- because campaign classes are homebrew. ON DELETE SET NULL so deleting a
-- homebrew class neither fails nor destroys the character's class entry.
ALTER TABLE character_classes ADD COLUMN name VARCHAR(120);
ALTER TABLE character_classes ADD COLUMN class_id BIGINT;
ALTER TABLE character_classes
    ADD CONSTRAINT character_classes_class_id_fkey
    FOREIGN KEY (class_id) REFERENCES classes (id) ON DELETE SET NULL;
