package org.wolvitor.migrations;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// V38 (character creation part B2a): the ability value on character_picks and
// the imported flag on characters. NOT_SUPPORTED for the same reason as
// CharacterPicksMigrationTest: a failed statement aborts a Postgres transaction.
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class AbilityPicksMigrationTest extends PostgresMigrationTestBase {

    private static final String INSERT_CHARACTER = "INSERT INTO characters (campaign_id, owner_id, name, heroic_inspiration, "
            + "saving_throw_strength_proficient, saving_throw_dexterity_proficient, saving_throw_constitution_proficient, "
            + "saving_throw_intelligence_proficient, saving_throw_wisdom_proficient, saving_throw_charisma_proficient, manual_review) "
            + "VALUES (1, 5, 'V38', false, false, false, false, false, false, false, false) RETURNING id";

    @Autowired
    private JdbcTemplate jdbc;

    private final List<Long> classIds = new ArrayList<>();
    private final List<Long> characterIds = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        characterIds.forEach(id -> {
            jdbc.update("DELETE FROM character_picks WHERE character_id = ?", id);
            jdbc.update("DELETE FROM characters WHERE id = ?", id);
        });
        classIds.forEach(id -> {
            jdbc.update("DELETE FROM features WHERE class_id = ?", id);
            jdbc.update("DELETE FROM classes WHERE id = ?", id);
        });
    }

    @Test
    void abilityPickIsAValue() {
        long character = insertCharacter();
        long selection = insertFeature(insertClass("V38 Class A"));

        jdbc.update("INSERT INTO character_picks (character_id, selection_feature_id, ability) VALUES (?, ?, 'STR')",
                character, selection);

        assertThat(jdbc.queryForObject("SELECT ability FROM character_picks WHERE character_id = ?", String.class, character))
                .isEqualTo("STR");
    }

    @Test
    void sameAbilityTwiceIsAllowed() {
        long character = insertCharacter();
        long selection = insertFeature(insertClass("V38 Class B"));

        for (int i = 0; i < 2; i++) {
            jdbc.update("INSERT INTO character_picks (character_id, selection_feature_id, ability) VALUES (?, ?, 'STR')",
                    character, selection);
        }

        assertThat(jdbc.queryForObject("SELECT count(*) FROM character_picks WHERE character_id = ?", Integer.class, character))
                .isEqualTo(2);
    }

    @Test
    void abilityIsChecked() {
        long character = insertCharacter();
        long selection = insertFeature(insertClass("V38 Class C"));

        assertThatThrownBy(() -> jdbc.update("INSERT INTO character_picks (character_id, selection_feature_id, ability) "
                + "VALUES (?, ?, 'LUCK')", character, selection))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("character_picks_ability_check");
    }

    @Test
    void stillExactlyOneValue() {
        long character = insertCharacter();
        long selection = insertFeature(insertClass("V38 Class D"));

        assertThatThrownBy(() -> jdbc.update("INSERT INTO character_picks "
                + "(character_id, selection_feature_id, option_feature_id, ability) VALUES (?, ?, ?, 'STR')",
                character, selection, selection))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("character_picks_one_value");
        assertThatThrownBy(() -> jdbc.update("INSERT INTO character_picks (character_id, selection_feature_id) VALUES (?, ?)",
                character, selection))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("character_picks_one_value");
    }

    @Test
    void importedDefaultsToFalse() {
        long character = insertCharacter();

        assertThat(jdbc.queryForObject("SELECT imported FROM characters WHERE id = ?", Boolean.class, character)).isFalse();
    }

    @Test
    void existingImportedCharactersAreFlagged() {
        DataSource db = PostgresTestContainer.newDatabase("ability_picks_v38");
        MigrationTestSupport.flyway(db).target("37").load().migrate();
        JdbcTemplate old = new JdbcTemplate(db);

        long withBonus = insertCharacterAt(old);
        old.update("UPDATE characters SET proficiency_bonus = 2 WHERE id = ?", withBonus);
        long withAdjustment = insertCharacterAt(old);
        old.update("INSERT INTO character_value_modifications (character_id, slot, type, origin, \"value\", label) "
                + "VALUES (?, 'STRENGTH', 'BONUS', 'MANUAL', 1, 'Imported adjustment')", withAdjustment);
        long withFeat = insertCharacterAt(old);
        old.update("INSERT INTO character_feats (character_id, feat_name, position) VALUES (?, 'Alert', 0)", withFeat);
        // An adjustment on any of the other four owners counts as well.
        long withSaveAdjustment = insertCharacterAt(old);
        insertSaveModification(old, withSaveAdjustment, "Imported adjustment");
        long withSkillAdjustment = insertCharacterAt(old);
        insertSkillModification(old, withSkillAdjustment, "Imported adjustment");
        long withSpeedAdjustment = insertCharacterAt(old);
        insertSpeedModification(old, withSpeedAdjustment, "Imported adjustment");
        long withSenseAdjustment = insertCharacterAt(old);
        insertSenseModification(old, withSenseAdjustment, "Imported adjustment");
        long plain = insertCharacterAt(old);
        // a manual modification with another label does not count, on any owner
        old.update("INSERT INTO character_value_modifications (character_id, slot, type, origin, \"value\", label) "
                + "VALUES (?, 'STRENGTH', 'BONUS', 'MANUAL', 1, 'Belt')", plain);
        insertSaveModification(old, plain, "Cloak");
        insertSkillModification(old, plain, "Gloves");
        insertSpeedModification(old, plain, "Boots");
        insertSenseModification(old, plain, "Goggles");

        MigrationTestSupport.flyway(db).target("38").load().migrate();

        assertThat(imported(old, withBonus)).isTrue();
        assertThat(imported(old, withAdjustment)).isTrue();
        assertThat(imported(old, withFeat)).isTrue();
        assertThat(imported(old, withSaveAdjustment)).isTrue();
        assertThat(imported(old, withSkillAdjustment)).isTrue();
        assertThat(imported(old, withSpeedAdjustment)).isTrue();
        assertThat(imported(old, withSenseAdjustment)).isTrue();
        assertThat(imported(old, plain)).isFalse();
    }

    private static void insertSaveModification(JdbcTemplate db, long character, String label) {
        db.update("INSERT INTO saving_throw_modifications (character_id, ability, type, origin, \"value\", label) "
                + "VALUES (?, 'WIS', 'BONUS', 'MANUAL', 1, ?)", character, label);
    }

    private static void insertSkillModification(JdbcTemplate db, long character, String label) {
        long skill = db.queryForObject("INSERT INTO character_skills (character_id, disadvantage) "
                + "VALUES (?, false) RETURNING id", Long.class, character);
        db.update("INSERT INTO skill_modifications (character_skill_id, type, origin, \"value\", label) "
                + "VALUES (?, 'BONUS', 'MANUAL', 1, ?)", skill, label);
    }

    private static void insertSpeedModification(JdbcTemplate db, long character, String label) {
        long entry = db.queryForObject("INSERT INTO speed_entries (character_id, type, base_value) "
                + "VALUES (?, 'WALKING', 30) RETURNING id", Long.class, character);
        db.update("INSERT INTO speed_modifications (speed_entry_id, type, origin, \"value\", label) "
                + "VALUES (?, 'BONUS', 'MANUAL', 5, ?)", entry, label);
    }

    private static void insertSenseModification(JdbcTemplate db, long character, String label) {
        long entry = db.queryForObject("INSERT INTO sense_entries (character_id, type, base_value) "
                + "VALUES (?, 'DARKVISION', 60) RETURNING id", Long.class, character);
        db.update("INSERT INTO sense_modifications (sense_entry_id, type, origin, \"value\", label) "
                + "VALUES (?, 'BONUS', 'MANUAL', 60, ?)", entry, label);
    }

    private static boolean imported(JdbcTemplate db, long id) {
        return db.queryForObject("SELECT imported FROM characters WHERE id = ?", Boolean.class, id);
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
        long id = insertCharacterAt(jdbc);
        characterIds.add(id);
        return id;
    }

    private static long insertCharacterAt(JdbcTemplate db) {
        return db.queryForObject(INSERT_CHARACTER, Long.class);
    }
}
