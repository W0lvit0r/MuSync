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

// V40 (character creation part B3a): class spell lists, spell picks, spell
// choice settings, pick-owned use counters. NOT_SUPPORTED for the same reason
// as FeatChoicesMigrationTest: a failed statement aborts a Postgres transaction.
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class SpellPicksMigrationTest extends PostgresMigrationTestBase {

    private static final String INSERT_CHARACTER = "INSERT INTO characters (campaign_id, owner_id, name, heroic_inspiration, "
            + "saving_throw_strength_proficient, saving_throw_dexterity_proficient, saving_throw_constitution_proficient, "
            + "saving_throw_intelligence_proficient, saving_throw_wisdom_proficient, saving_throw_charisma_proficient, manual_review) "
            + "VALUES (1, 5, 'V40', false, false, false, false, false, false, false, false) RETURNING id";

    @Autowired
    private JdbcTemplate jdbc;

    private final List<Long> classIds = new ArrayList<>();
    private final List<Long> characterIds = new ArrayList<>();
    private final List<Long> spellIds = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        characterIds.forEach(id -> jdbc.update("DELETE FROM characters WHERE id = ?", id));
        spellIds.forEach(id -> jdbc.update("DELETE FROM spells WHERE id = ?", id));
        classIds.forEach(id -> {
            jdbc.update("DELETE FROM features WHERE class_id = ?", id);
            jdbc.update("DELETE FROM classes WHERE id = ?", id);
        });
    }

    @Test
    void classSpellLinkIsUnique() {
        long classId = insertClass("V40 Class A");
        long spell = insertSpell("V40 Spell A");
        jdbc.update("INSERT INTO class_spells (class_id, spell_id) VALUES (?, ?)", classId, spell);

        assertThatThrownBy(() -> jdbc.update("INSERT INTO class_spells (class_id, spell_id) VALUES (?, ?)", classId, spell))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("class_spells_pkey");
    }

    @Test
    void deletingAClassOrSpellDeletesTheLink() {
        long classA = insertClass("V40 Class B");
        long classB = insertClass("V40 Class C");
        long spellA = insertSpell("V40 Spell B");
        long spellB = insertSpell("V40 Spell C");
        jdbc.update("INSERT INTO class_spells (class_id, spell_id) VALUES (?, ?)", classA, spellA);
        jdbc.update("INSERT INTO class_spells (class_id, spell_id) VALUES (?, ?)", classB, spellB);

        jdbc.update("DELETE FROM classes WHERE id = ?", classA);
        jdbc.update("DELETE FROM spells WHERE id = ?", spellB);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM class_spells WHERE class_id IN (?, ?)", Integer.class,
                classA, classB)).isZero();
    }

    @Test
    void spellPickIsAValue() {
        long character = insertCharacter();
        long selection = insertFeature(insertClass("V40 Class D"));
        long spell = insertSpell("V40 Spell D");

        jdbc.update("INSERT INTO character_picks (character_id, selection_feature_id, spell_id) VALUES (?, ?, ?)",
                character, selection, spell);

        assertThat(jdbc.queryForObject("SELECT spell_id FROM character_picks WHERE character_id = ?", Long.class,
                character)).isEqualTo(spell);
    }

    @Test
    void pickStillHasExactlyOneValue() {
        long character = insertCharacter();
        long selection = insertFeature(insertClass("V40 Class E"));
        long spell = insertSpell("V40 Spell E");

        assertThatThrownBy(() -> jdbc.update("INSERT INTO character_picks (character_id, selection_feature_id, ability, "
                + "spell_id) VALUES (?, ?, 'STR', ?)", character, selection, spell))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("character_picks_one_value");
    }

    @Test
    void deletingAPickedSpellIsRestricted() {
        long character = insertCharacter();
        long selection = insertFeature(insertClass("V40 Class F"));
        long spell = insertSpell("V40 Spell F");
        jdbc.update("INSERT INTO character_picks (character_id, selection_feature_id, spell_id) VALUES (?, ?, ?)",
                character, selection, spell);

        assertThatThrownBy(() -> jdbc.update("DELETE FROM spells WHERE id = ?", spell))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("character_picks_spell_id_fkey");
    }

    @Test
    void spellAccessIsChecked() {
        long classId = insertClass("V40 Class G");

        assertThatThrownBy(() -> jdbc.update("INSERT INTO features (class_id, level, description, name, spell_access) "
                + "VALUES (?, 1, 'd', 'F', 'OFTEN')", classId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("features_spell_access_check");
        jdbc.update("INSERT INTO features (class_id, level, description, name, spell_access) "
                + "VALUES (?, 1, 'd', 'F', 'AT_WILL')", classId);
    }

    @Test
    void spellRegainIsChecked() {
        long classId = insertClass("V40 Class H");

        assertThatThrownBy(() -> jdbc.update("INSERT INTO features (class_id, level, description, name, spell_access, "
                + "spell_uses, spell_regain_at) VALUES (?, 1, 'd', 'F', 'LIMITED', 1, 'DAWN')", classId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("features_spell_regain_at_check");
        jdbc.update("INSERT INTO features (class_id, level, description, name, spell_access, spell_uses, spell_regain_at) "
                + "VALUES (?, 1, 'd', 'F', 'LIMITED', 1, 'SHORT_REST')", classId);
    }

    @Test
    void ritualAndAttackRollDefaultToFalse() {
        long feature = insertFeature(insertClass("V40 Class I"));

        assertThat(jdbc.queryForObject("SELECT ritual_only FROM features WHERE id = ?", Boolean.class, feature)).isFalse();
        assertThat(jdbc.queryForObject("SELECT attack_roll_only FROM features WHERE id = ?", Boolean.class, feature))
                .isFalse();
    }

    @Test
    void useStateTakesAPick() {
        long character = insertCharacter();
        long selection = insertFeature(insertClass("V40 Class J"));
        long spell = insertSpell("V40 Spell J");
        long pick = insertPick(character, selection, spell);
        long feat = jdbc.queryForObject("INSERT INTO character_feats (character_id, feat_name, position) "
                + "VALUES (?, 'Alert', 0) RETURNING id", Long.class, character);
        long featPick = jdbc.queryForObject("INSERT INTO character_feat_picks (character_feat_id, selection_feature_id, "
                + "ability) VALUES (?, ?, 'STR') RETURNING id", Long.class, feat, selection);

        jdbc.update("INSERT INTO character_use_state (character_id, character_pick_id, used) VALUES (?, ?, 1)",
                character, pick);
        jdbc.update("INSERT INTO character_use_state (character_id, character_feat_pick_id, used) VALUES (?, ?, 1)",
                character, featPick);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM character_use_state WHERE character_id = ?", Integer.class,
                character)).isEqualTo(2);
        assertThatThrownBy(() -> jdbc.update("INSERT INTO character_use_state (character_id, feature_id, "
                + "character_pick_id, used) VALUES (?, ?, ?, 0)", character, selection, pick))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("character_use_state_one_source");
    }

    @Test
    void deletingThePickDeletesItsUseState() {
        long character = insertCharacter();
        long selection = insertFeature(insertClass("V40 Class K"));
        long pick = insertPick(character, selection, insertSpell("V40 Spell K"));
        jdbc.update("INSERT INTO character_use_state (character_id, character_pick_id, used) VALUES (?, ?, 1)",
                character, pick);

        jdbc.update("DELETE FROM character_picks WHERE id = ?", pick);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM character_use_state WHERE character_id = ?", Integer.class,
                character)).isZero();
    }

    @Test
    void onePickHasOneCounter() {
        long character = insertCharacter();
        long selection = insertFeature(insertClass("V40 Class L"));
        long pick = insertPick(character, selection, insertSpell("V40 Spell L"));
        jdbc.update("INSERT INTO character_use_state (character_id, character_pick_id, used) VALUES (?, ?, 1)",
                character, pick);

        assertThatThrownBy(() -> jdbc.update("INSERT INTO character_use_state (character_id, character_pick_id, used) "
                + "VALUES (?, ?, 0)", character, pick))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("character_use_state_pick_key");
    }

    private long insertPick(long character, long selection, long spell) {
        return jdbc.queryForObject("INSERT INTO character_picks (character_id, selection_feature_id, spell_id) "
                + "VALUES (?, ?, ?) RETURNING id", Long.class, character, selection, spell);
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

    private long insertSpell(String name) {
        long id = jdbc.queryForObject("INSERT INTO spells (campaign_id, name, level, casting_time_amount, concentration, "
                + "duration, material_component, ritual, somatic_component, verbal_component) "
                + "VALUES (1, ?, 1, 1, false, 0, false, false, false, false) RETURNING id", Long.class, name);
        spellIds.add(id);
        return id;
    }

    private long insertCharacter() {
        long id = jdbc.queryForObject(INSERT_CHARACTER, Long.class);
        characterIds.add(id);
        return id;
    }
}
