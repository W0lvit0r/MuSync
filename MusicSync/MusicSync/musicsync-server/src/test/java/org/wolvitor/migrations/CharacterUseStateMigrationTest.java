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

// V33 (E2 sheet-parity plan): per-character spent uses for features and
// limited spell effects, keyed per feat copy.
//
// NOT_SUPPORTED: several tests below mix an expected constraint violation
// with a following successful insert in the same method. On real Postgres a
// failed statement aborts the ambient transaction, so this opts out of
// @DataJpaTest's per-test transaction (same fix as AttunementConcurrencyTest)
// and cleans up manually instead of relying on rollback.
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class CharacterUseStateMigrationTest extends PostgresMigrationTestBase {

    @Autowired
    private JdbcTemplate jdbc;

    private final List<Long> characterFeatIds = new ArrayList<>();
    private final List<Long> spellEffectIds = new ArrayList<>();
    private final List<Long> featureIds = new ArrayList<>();
    private final List<Long> characterIds = new ArrayList<>();
    private final List<Long> classIds = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        characterFeatIds.forEach(id -> jdbc.update("DELETE FROM character_feats WHERE id = ?", id));
        spellEffectIds.forEach(id -> jdbc.update("DELETE FROM spell_effects WHERE id = ?", id));
        featureIds.forEach(id -> jdbc.update("DELETE FROM features WHERE id = ?", id));
        characterIds.forEach(id -> jdbc.update("DELETE FROM characters WHERE id = ?", id));
        classIds.forEach(id -> jdbc.update("DELETE FROM classes WHERE id = ?", id));
    }

    @Test
    void exactlyOneSourceEnforced() {
        long character = insertCharacter();
        long feature = insertFeature(insertClass("UseState Class A"), "Feature A");
        long spellEffect = insertSpellEffect();

        // both feature_id and spell_effect_id set
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO character_use_state (character_id, feature_id, spell_effect_id, used) VALUES (?, ?, ?, 0)",
                character, feature, spellEffect))
                .isInstanceOf(DataIntegrityViolationException.class);
        // neither set
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO character_use_state (character_id, used) VALUES (?, 0)", character))
                .isInstanceOf(DataIntegrityViolationException.class);

        long featureRow = jdbc.queryForObject(
                "INSERT INTO character_use_state (character_id, feature_id, used) VALUES (?, ?, 0) RETURNING id",
                Long.class, character, feature);
        long effectRow = jdbc.queryForObject(
                "INSERT INTO character_use_state (character_id, spell_effect_id, used) VALUES (?, ?, 0) RETURNING id",
                Long.class, character, spellEffect);

        assertThat(jdbc.queryForObject("SELECT feature_id FROM character_use_state WHERE id = ?", Long.class, featureRow))
                .isEqualTo(feature);
        assertThat(jdbc.queryForObject("SELECT spell_effect_id FROM character_use_state WHERE id = ?", Long.class, effectRow))
                .isEqualTo(spellEffect);
    }

    @Test
    void usedNonNegative() {
        long character = insertCharacter();
        long feature = insertFeature(insertClass("UseState Class B"), "Feature B");

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO character_use_state (character_id, feature_id, used) VALUES (?, ?, -1)", character, feature))
                .isInstanceOf(DataIntegrityViolationException.class);

        long row = jdbc.queryForObject(
                "INSERT INTO character_use_state (character_id, feature_id, used) VALUES (?, ?, 0) RETURNING id",
                Long.class, character, feature);
        assertThat(jdbc.queryForObject("SELECT used FROM character_use_state WHERE id = ?", Integer.class, row))
                .isZero();
    }

    @Test
    void uniquePerScopePartialIndexes() {
        long character = insertCharacter();
        long feature = insertFeature(insertClass("UseState Class C"), "Feature C");
        long spellEffect = insertSpellEffect();
        long characterFeat = insertCharacterFeat(character, "Feat C");

        // (character, feature, NULL) twice -> violation
        jdbc.update("INSERT INTO character_use_state (character_id, feature_id, used) VALUES (?, ?, 0)", character, feature);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO character_use_state (character_id, feature_id, used) VALUES (?, ?, 0)", character, feature))
                .isInstanceOf(DataIntegrityViolationException.class);

        // (character, feature, characterFeat) twice -> violation
        jdbc.update("INSERT INTO character_use_state (character_id, feature_id, character_feat_id, used) VALUES (?, ?, ?, 0)",
                character, feature, characterFeat);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO character_use_state (character_id, feature_id, character_feat_id, used) VALUES (?, ?, ?, 0)",
                character, feature, characterFeat))
                .isInstanceOf(DataIntegrityViolationException.class);

        // same shape for spell_effect_id
        jdbc.update("INSERT INTO character_use_state (character_id, spell_effect_id, used) VALUES (?, ?, 0)", character, spellEffect);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO character_use_state (character_id, spell_effect_id, used) VALUES (?, ?, 0)", character, spellEffect))
                .isInstanceOf(DataIntegrityViolationException.class);

        jdbc.update("INSERT INTO character_use_state (character_id, spell_effect_id, character_feat_id, used) VALUES (?, ?, ?, 0)",
                character, spellEffect, characterFeat);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO character_use_state (character_id, spell_effect_id, character_feat_id, used) VALUES (?, ?, ?, 0)",
                character, spellEffect, characterFeat))
                .isInstanceOf(DataIntegrityViolationException.class);

        // the NULL-characterFeat row and the characterFeat-scoped row coexist for both feature and spell_effect
        assertThat(jdbc.queryForObject("SELECT count(*) FROM character_use_state WHERE character_id = ?", Long.class, character))
                .isEqualTo(4L);
    }

    @Test
    void cascadesOnEveryParent() {
        // deleting the character
        long characterA = insertCharacter();
        long featureA = insertFeature(insertClass("UseState Cascade A"), "Feature Cascade A");
        long rowA = jdbc.queryForObject(
                "INSERT INTO character_use_state (character_id, feature_id, used) VALUES (?, ?, 0) RETURNING id",
                Long.class, characterA, featureA);
        jdbc.update("DELETE FROM characters WHERE id = ?", characterA);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM character_use_state WHERE id = ?", Long.class, rowA)).isZero();

        // deleting the feature
        long characterB = insertCharacter();
        long featureB = insertFeature(insertClass("UseState Cascade B"), "Feature Cascade B");
        long rowB = jdbc.queryForObject(
                "INSERT INTO character_use_state (character_id, feature_id, used) VALUES (?, ?, 0) RETURNING id",
                Long.class, characterB, featureB);
        jdbc.update("DELETE FROM features WHERE id = ?", featureB);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM character_use_state WHERE id = ?", Long.class, rowB)).isZero();

        // deleting the spell effect
        long characterC = insertCharacter();
        long spellEffectC = insertSpellEffect();
        long rowC = jdbc.queryForObject(
                "INSERT INTO character_use_state (character_id, spell_effect_id, used) VALUES (?, ?, 0) RETURNING id",
                Long.class, characterC, spellEffectC);
        jdbc.update("DELETE FROM spell_effects WHERE id = ?", spellEffectC);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM character_use_state WHERE id = ?", Long.class, rowC)).isZero();

        // deleting the character_feat
        long characterD = insertCharacter();
        long featureD = insertFeature(insertClass("UseState Cascade D"), "Feature Cascade D");
        long characterFeatD = insertCharacterFeat(characterD, "Feat D");
        long rowD = jdbc.queryForObject(
                "INSERT INTO character_use_state (character_id, feature_id, character_feat_id, used) VALUES (?, ?, ?, 0) RETURNING id",
                Long.class, characterD, featureD, characterFeatD);
        jdbc.update("DELETE FROM character_feats WHERE id = ?", characterFeatD);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM character_use_state WHERE id = ?", Long.class, rowD)).isZero();
    }

    private long insertCharacter() {
        long id = jdbc.queryForObject("""
                INSERT INTO characters (campaign_id, owner_id, name, heroic_inspiration, manual_review,
                    saving_throw_strength_proficient, saving_throw_dexterity_proficient,
                    saving_throw_constitution_proficient, saving_throw_intelligence_proficient,
                    saving_throw_wisdom_proficient, saving_throw_charisma_proficient)
                VALUES (1, 5, 'Use State Pip', false, false, false, false, false, false, false, false)
                RETURNING id
                """, Long.class);
        characterIds.add(id);
        return id;
    }

    private long insertClass(String name) {
        long id = jdbc.queryForObject("INSERT INTO classes (campaign_id, name) VALUES (1, ?) RETURNING id", Long.class, name);
        classIds.add(id);
        return id;
    }

    private long insertFeature(long classId, String name) {
        long id = jdbc.queryForObject(
                "INSERT INTO features (class_id, level, description, name) VALUES (?, 1, 'd', ?) RETURNING id",
                Long.class, classId, name);
        featureIds.add(id);
        return id;
    }

    private long insertSpellEffect() {
        long id = jdbc.queryForObject("INSERT INTO spell_effects (access_type) VALUES ('PERMANENT') RETURNING id", Long.class);
        spellEffectIds.add(id);
        return id;
    }

    private long insertCharacterFeat(long characterId, String featName) {
        long id = jdbc.queryForObject(
                "INSERT INTO character_feats (character_id, feat_name, position) VALUES (?, ?, 0) RETURNING id",
                Long.class, characterId, featName);
        characterFeatIds.add(id);
        return id;
    }
}
