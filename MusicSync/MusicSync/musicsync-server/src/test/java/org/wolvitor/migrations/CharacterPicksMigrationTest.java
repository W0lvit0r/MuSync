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

// V37 (character creation part B1): character_picks, feature_selection_values
// and the proficiency-choice columns on features. NOT_SUPPORTED for the same
// reason as DerivedSheetValuesMigrationTest: a failed statement aborts a
// Postgres transaction.
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class CharacterPicksMigrationTest extends PostgresMigrationTestBase {

    @Autowired
    private JdbcTemplate jdbc;

    private final List<Long> classIds = new ArrayList<>();
    private final List<Long> characterIds = new ArrayList<>();
    private final List<Long> skillIds = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        characterIds.forEach(id -> {
            jdbc.update("DELETE FROM character_picks WHERE character_id = ?", id);
            jdbc.update("DELETE FROM characters WHERE id = ?", id);
        });
        classIds.forEach(id -> {
            jdbc.update("DELETE FROM feature_selection_values WHERE feature_id IN (SELECT id FROM features WHERE class_id = ?)", id);
            jdbc.update("DELETE FROM features WHERE class_id = ?", id);
            jdbc.update("DELETE FROM classes WHERE id = ?", id);
        });
        skillIds.forEach(id -> jdbc.update("DELETE FROM skill_definitions WHERE id = ?", id));
    }

    @Test
    void picksNeedExactlyOneValue() {
        long character = insertCharacter();
        long selection = insertFeature(insertClass("V37 Class A"));

        assertThatThrownBy(() -> jdbc.update("INSERT INTO character_picks (character_id, selection_feature_id) VALUES (?, ?)",
                character, selection))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("character_picks_one_value");
        assertThatThrownBy(() -> jdbc.update("INSERT INTO character_picks "
                + "(character_id, selection_feature_id, option_feature_id, proficiency_value) VALUES (?, ?, ?, 'LONGSWORD')",
                character, selection, selection))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("character_picks_one_value");
    }

    @Test
    void deletingACharacterDeletesItsPicks() {
        long character = insertCharacter();
        long pick = insertValuePick(character, insertFeature(insertClass("V37 Class B")));

        jdbc.update("DELETE FROM characters WHERE id = ?", character);

        assertThat(pickCount(pick)).isZero();
    }

    @Test
    void deletingTheSelectionFeatureDeletesThePick() {
        long character = insertCharacter();
        long selection = insertFeature(insertClass("V37 Class C"));
        long pick = insertValuePick(character, selection);

        jdbc.update("DELETE FROM features WHERE id = ?", selection);

        assertThat(pickCount(pick)).isZero();
    }

    @Test
    void deletingTheOptionFeatureDeletesThePick() {
        long character = insertCharacter();
        long classId = insertClass("V37 Class D");
        long selection = insertFeature(classId);
        long option = insertFeature(classId);
        long pick = jdbc.queryForObject("INSERT INTO character_picks (character_id, selection_feature_id, option_feature_id) "
                + "VALUES (?, ?, ?) RETURNING id", Long.class, character, selection, option);

        jdbc.update("DELETE FROM features WHERE id = ?", option);

        assertThat(pickCount(pick)).isZero();
    }

    @Test
    void allowedValuesNeedExactlyOneValue() {
        long feature = insertFeature(insertClass("V37 Class E"));

        assertThatThrownBy(() -> jdbc.update("INSERT INTO feature_selection_values (feature_id) VALUES (?)", feature))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("feature_selection_values_one_value");
        long skill = jdbc.queryForObject("INSERT INTO skill_definitions (main_ability, name) VALUES ('WIS', 'V37 Skill') RETURNING id", Long.class);
        skillIds.add(skill);
        assertThatThrownBy(() -> jdbc.update("INSERT INTO feature_selection_values "
                + "(feature_id, proficiency_value, skill_definition_id) VALUES (?, 'LONGSWORD', ?)", feature, skill))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("feature_selection_values_one_value");
    }

    @Test
    void deletingAFeatureDeletesItsAllowedValues() {
        long feature = insertFeature(insertClass("V37 Class F"));
        long value = jdbc.queryForObject("INSERT INTO feature_selection_values (feature_id, proficiency_value) "
                + "VALUES (?, 'LONGSWORD') RETURNING id", Long.class, feature);

        jdbc.update("DELETE FROM features WHERE id = ?", feature);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM feature_selection_values WHERE id = ?", Integer.class, value))
                .isZero();
    }

    @Test
    void proficiencyLevelIsFullOrExpertise() {
        long feature = insertFeature(insertClass("V37 Class G"));

        assertThatThrownBy(() -> jdbc.update("UPDATE features SET proficiency_level = 'HALF' WHERE id = ?", feature))
                .isInstanceOf(DataIntegrityViolationException.class);
        jdbc.update("UPDATE features SET proficiency_level = 'EXPERTISE' WHERE id = ?", feature);
        assertThat(jdbc.queryForObject("SELECT proficiency_level FROM features WHERE id = ?", String.class, feature))
                .isEqualTo("EXPERTISE");
    }

    @Test
    void classScopeIsChecked() {
        long feature = insertFeature(insertClass("V37 Class H"));

        assertThatThrownBy(() -> jdbc.update("UPDATE features SET class_scope = 'SOMETIMES' WHERE id = ?", feature))
                .isInstanceOf(DataIntegrityViolationException.class);
        jdbc.update("UPDATE features SET class_scope = 'MULTICLASS' WHERE id = ?", feature);
        assertThat(jdbc.queryForObject("SELECT class_scope FROM features WHERE id = ?", String.class, feature))
                .isEqualTo("MULTICLASS");
    }

    @Test
    void requiresProficiencyDefaultsToFalse() {
        long feature = insertFeature(insertClass("V37 Class I"));

        assertThat(jdbc.queryForObject("SELECT requires_proficiency FROM features WHERE id = ?", Boolean.class, feature))
                .isFalse();
    }

    private int pickCount(long pickId) {
        return jdbc.queryForObject("SELECT count(*) FROM character_picks WHERE id = ?", Integer.class, pickId);
    }

    private long insertValuePick(long characterId, long selectionId) {
        return jdbc.queryForObject("INSERT INTO character_picks (character_id, selection_feature_id, proficiency_value) "
                + "VALUES (?, ?, 'LONGSWORD') RETURNING id", Long.class, characterId, selectionId);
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

    private long insertCharacter() {
        long id = jdbc.queryForObject("INSERT INTO characters (campaign_id, owner_id, name, heroic_inspiration, saving_throw_strength_proficient, "
                + "saving_throw_dexterity_proficient, saving_throw_constitution_proficient, saving_throw_intelligence_proficient, "
                + "saving_throw_wisdom_proficient, saving_throw_charisma_proficient, manual_review) "
                + "VALUES (1, 5, 'V37', false, false, false, false, false, false, false, false) RETURNING id", Long.class);
        characterIds.add(id);
        return id;
    }
}
