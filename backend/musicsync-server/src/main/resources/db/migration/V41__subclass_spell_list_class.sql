-- V41: a subclass that casts on its own (Eldritch Knight) names the class
-- whose spell list it uses.
ALTER TABLE subclasses
    ADD COLUMN spell_list_class_id BIGINT REFERENCES classes (id) ON DELETE RESTRICT;
CREATE INDEX idx_subclasses_spell_list_class ON subclasses (spell_list_class_id);
