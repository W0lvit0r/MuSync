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

// V39 (character creation part B2b): the choice a feat fills, proficiency picks
// on feat picks, and two new properties on choice features. NOT_SUPPORTED for the
// same reason as AbilityPicksMigrationTest: a failed statement aborts a Postgres
// transaction.
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class FeatChoicesMigrationTest extends PostgresMigrationTestBase {

    private static final String INSERT_CHARACTER = "INSERT INTO characters (campaign_id, owner_id, name, heroic_inspiration, "
            + "saving_throw_strength_proficient, saving_throw_dexterity_proficient, saving_throw_constitution_proficient, "
            + "saving_throw_intelligence_proficient, saving_throw_wisdom_proficient, saving_throw_charisma_proficient, manual_review) "
            + "VALUES (1, 5, 'V39', false, false, false, false, false, false, false, false) RETURNING id";

    @Autowired
    private JdbcTemplate jdbc;

    private final List<Long> classIds = new ArrayList<>();
    private final List<Long> characterIds = new ArrayList<>();
    private final List<Long> skillIds = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        characterIds.forEach(id -> jdbc.update("DELETE FROM characters WHERE id = ?", id));
        skillIds.forEach(id -> jdbc.update("DELETE FROM skill_definitions WHERE id = ?", id));
        classIds.forEach(id -> {
            jdbc.update("DELETE FROM features WHERE class_id = ?", id);
            jdbc.update("DELETE FROM classes WHERE id = ?", id);
        });
    }

    @Test
    void featPickTakesAProficiencyValue() {
        long feat = insertFeat(insertCharacter(), null);
        long selection = insertFeature(insertClass("V39 Class A"));

        jdbc.update("INSERT INTO character_feat_picks (character_feat_id, selection_feature_id, proficiency_value) "
                + "VALUES (?, ?, 'Dwarvish')", feat, selection);

        assertThat(jdbc.queryForObject("SELECT proficiency_value FROM character_feat_picks WHERE character_feat_id = ?",
                String.class, feat)).isEqualTo("Dwarvish");
    }

    @Test
    void featPickTakesASkill() {
        long feat = insertFeat(insertCharacter(), null);
        long selection = insertFeature(insertClass("V39 Class B"));
        long skill = insertSkill("V39 Skill B");

        jdbc.update("INSERT INTO character_feat_picks (character_feat_id, selection_feature_id, skill_definition_id) "
                + "VALUES (?, ?, ?)", feat, selection, skill);

        assertThat(jdbc.queryForObject("SELECT skill_definition_id FROM character_feat_picks WHERE character_feat_id = ?",
                Long.class, feat)).isEqualTo(skill);
    }

    @Test
    void featPickStillHasExactlyOneValue() {
        long feat = insertFeat(insertCharacter(), null);
        long selection = insertFeature(insertClass("V39 Class C"));

        assertThatThrownBy(() -> jdbc.update("INSERT INTO character_feat_picks "
                + "(character_feat_id, selection_feature_id, proficiency_value, ability) VALUES (?, ?, 'Dwarvish', 'STR')",
                feat, selection))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("character_feat_picks_one_value");
        assertThatThrownBy(() -> jdbc.update("INSERT INTO character_feat_picks (character_feat_id, selection_feature_id) "
                + "VALUES (?, ?)", feat, selection))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("character_feat_picks_one_value");
    }

    @Test
    void deletingTheChoiceDetachesTheFeat() {
        long choice = insertFeature(insertClass("V39 Class D"));
        long feat = insertFeat(insertCharacter(), choice);
        assertThat(choiceOf(feat)).isEqualTo(choice);

        jdbc.update("DELETE FROM features WHERE id = ?", choice);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM character_feats WHERE id = ?", Integer.class, feat)).isEqualTo(1);
        assertThat(choiceOf(feat)).isNull();
    }

    @Test
    void secondCategoryIsChecked() {
        long classId = insertClass("V39 Class E");

        assertThatThrownBy(() -> jdbc.update("INSERT INTO features (class_id, level, description, name, "
                + "second_proficiency_category) VALUES (?, 1, 'd', 'F', 'MAGIC')", classId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("features_second_proficiency_category_check");
        jdbc.update("INSERT INTO features (class_id, level, description, name, second_proficiency_category) "
                + "VALUES (?, 1, 'd', 'F', 'TOOL')", classId);
    }

    @Test
    void grantsSavingThrowDefaultsToFalse() {
        long feature = insertFeature(insertClass("V39 Class F"));

        assertThat(jdbc.queryForObject("SELECT grants_saving_throw FROM features WHERE id = ?", Boolean.class, feature))
                .isFalse();
    }

    private Long choiceOf(long feat) {
        return jdbc.queryForObject("SELECT choice_feature_id FROM character_feats WHERE id = ?", Long.class, feat);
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

    private long insertSkill(String name) {
        long id = jdbc.queryForObject("INSERT INTO skill_definitions (name, main_ability) VALUES (?, 'STR') RETURNING id",
                Long.class, name);
        skillIds.add(id);
        return id;
    }

    private long insertCharacter() {
        long id = jdbc.queryForObject(INSERT_CHARACTER, Long.class);
        characterIds.add(id);
        return id;
    }

    // choice may be null (a feat not attached to a choice).
    private long insertFeat(long character, Long choice) {
        if (choice == null) {
            return jdbc.queryForObject("INSERT INTO character_feats (character_id, feat_name, position) "
                    + "VALUES (?, 'Alert', 0) RETURNING id", Long.class, character);
        }
        return jdbc.queryForObject("INSERT INTO character_feats (character_id, feat_name, position, choice_feature_id) "
                + "VALUES (?, 'Alert', 0, ?) RETURNING id", Long.class, character, choice);
    }
}
