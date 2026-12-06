package org.wolvitor.migrations;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// V36 (derived-sheet-values plan): proficiency effects, class saving throws
// and spellcasting ability, first_class on class entries, widened slots.
// NOT_SUPPORTED for the same reason as CharacterUseStateMigrationTest: a
// failed statement aborts a Postgres transaction.
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class DerivedSheetValuesMigrationTest extends PostgresMigrationTestBase {

    @Autowired
    private JdbcTemplate jdbc;

    private final List<Long> classIds = new ArrayList<>();
    private final List<Long> characterIds = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        characterIds.forEach(id -> {
            jdbc.update("DELETE FROM character_value_modifications WHERE character_id = ?", id);
            jdbc.update("DELETE FROM character_classes WHERE character_id = ?", id);
            jdbc.update("DELETE FROM characters WHERE id = ?", id);
        });
        classIds.forEach(id -> {
            jdbc.update("DELETE FROM passives WHERE feature_id IN (SELECT id FROM features WHERE class_id = ?)", id);
            jdbc.update("DELETE FROM features WHERE class_id = ?", id);
            jdbc.update("DELETE FROM classes WHERE id = ?", id);
        });
    }

    @Test
    void proficiencyEffectRowsRoundTripAndCascadeWithTheirPassive() {
        long passive = insertPassive(insertFeature(insertClass("V36 Class A")));
        jdbc.update("INSERT INTO proficiency_effects (passive_id, category, value, first_class_only) "
                + "VALUES (?, 'ARMOR', 'HEAVY_ARMOR', true)", passive);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM proficiency_effects WHERE passive_id = ?",
                Integer.class, passive)).isEqualTo(1);
        jdbc.update("DELETE FROM passives WHERE id = ?", passive);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM proficiency_effects WHERE passive_id = ?",
                Integer.class, passive)).isZero();
    }

    @Test
    void proficiencyEffectLevelIsOnlyFullOrExpertise() {
        long passive = insertPassive(insertFeature(insertClass("V36 Class B")));
        assertThatThrownBy(() -> jdbc.update("INSERT INTO proficiency_effects (passive_id, category, level, first_class_only) "
                + "VALUES (?, 'SKILL', 'HALF', false)", passive))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void classSavingThrowsAndSpellcastingAbilityStore() {
        long cls = insertClass("V36 Class C");
        jdbc.update("INSERT INTO class_saving_throws (class_id, ability, ability_order) VALUES (?, 'WIS', 0)", cls);
        jdbc.update("UPDATE classes SET spellcasting_ability = 'WIS' WHERE id = ?", cls);
        assertThat(jdbc.queryForObject("SELECT spellcasting_ability FROM classes WHERE id = ?", String.class, cls))
                .isEqualTo("WIS");
        assertThatThrownBy(() -> jdbc.update("UPDATE classes SET spellcasting_ability = 'LUCK' WHERE id = ?", cls))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void newValueSlotsAreAccepted() {
        long character = insertCharacter();
        for (String slot : List.of("PROFICIENCY_BONUS", "MAX_HP", "PASSIVE_PERCEPTION", "PASSIVE_INSIGHT", "PASSIVE_INVESTIGATION")) {
            jdbc.update("INSERT INTO character_value_modifications (character_id, slot, type, origin, \"value\", label) "
                    + "VALUES (?, ?, 'BONUS', 'MANUAL', 1, 'x')", character, slot);
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM character_value_modifications WHERE character_id = ?",
                Integer.class, character)).isEqualTo(5);
    }

    @Test
    void firstClassDefaultsToFalse() {
        long character = insertCharacter();
        jdbc.update("INSERT INTO character_classes (character_id, name, level) VALUES (?, 'Cleric', 1)", character);
        assertThat(jdbc.queryForObject("SELECT first_class FROM character_classes WHERE character_id = ?",
                Boolean.class, character)).isFalse();
    }

    // D8: V36's first_class backfill already ran on an empty table, so its
    // UPDATE is replayed here verbatim against seeded rows -- scoped to this
    // test's characters (the trailing AND) so other tests' rows in the shared
    // container are left alone.
    @Test
    void firstClassBackfillMarksTheLowestIdPerCharacter() {
        long twoEntries = insertCharacter();
        long oneEntry = insertCharacter();
        long starting = insertEntry(twoEntries, "Fighter");
        long multiclass = insertEntry(twoEntries, "Wizard");
        long only = insertEntry(oneEntry, "Rogue");

        jdbc.update("UPDATE character_classes cc SET first_class = true "
                + "WHERE cc.id = (SELECT min(x.id) FROM character_classes x WHERE x.character_id = cc.character_id) "
                + "AND cc.character_id IN (?, ?)", twoEntries, oneEntry);

        assertThat(firstClass(starting)).isTrue();
        assertThat(firstClass(multiclass)).isFalse();
        assertThat(firstClass(only)).isTrue();
    }

    private long insertEntry(long characterId, String name) {
        return jdbc.queryForObject("INSERT INTO character_classes (character_id, name, level) VALUES (?, ?, 1) RETURNING id",
                Long.class, characterId, name);
    }

    private Boolean firstClass(long entryId) {
        return jdbc.queryForObject("SELECT first_class FROM character_classes WHERE id = ?", Boolean.class, entryId);
    }

    private long insertClass(String name) {
        long id = jdbc.queryForObject("INSERT INTO classes (campaign_id, name) VALUES (1, ?) RETURNING id", Long.class, name);
        classIds.add(id);
        return id;
    }

    private long insertFeature(long classId) {
        return jdbc.queryForObject("INSERT INTO features (class_id, level, description, name) "
                + "VALUES (?, 1, 'd', 'F') RETURNING id", Long.class, classId);
    }

    private long insertPassive(long featureId) {
        return jdbc.queryForObject("INSERT INTO passives (feature_id, name, description, requires_attunement) "
                + "VALUES (?, 'P', 'D', false) RETURNING id", Long.class, featureId);
    }

    private long insertCharacter() {
        long id = jdbc.queryForObject("INSERT INTO characters (campaign_id, owner_id, name, heroic_inspiration, saving_throw_strength_proficient, "
                + "saving_throw_dexterity_proficient, saving_throw_constitution_proficient, saving_throw_intelligence_proficient, "
                + "saving_throw_wisdom_proficient, saving_throw_charisma_proficient, manual_review) "
                + "VALUES (1, 5, 'V36', false, false, false, false, false, false, false, false) RETURNING id", Long.class);
        characterIds.add(id);
        return id;
    }
}
