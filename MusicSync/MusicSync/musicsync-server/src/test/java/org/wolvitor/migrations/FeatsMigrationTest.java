package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// V31: feats, feat-owned features with Selection types, prerequisites, and a
// character's feats and picks.
@Testcontainers(disabledWithoutDocker = true)
class FeatsMigrationTest {

    @Test
    void existingFeaturesPassEveryCheckAndTheNewConstraintsHold() {
        DataSource db = PostgresTestContainer.newDatabase("feats_v31");
        MigrationTestSupport.flyway(db).target("30").load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        long classId = jdbc.queryForObject(
                "INSERT INTO classes (campaign_id, name) VALUES (1, 'Fighter F') RETURNING id", Long.class);
        long granted = jdbc.queryForObject(
                "INSERT INTO features (class_id, level, description, name) VALUES (?, 1, 'd', 'Second Wind') RETURNING id",
                Long.class, classId);
        long choice = jdbc.queryForObject(
                "INSERT INTO features (class_id, level, description, name, kind) VALUES (?, 1, 'd', 'Fighting Style', 'CHOICE') RETURNING id",
                Long.class, classId);
        long option = jdbc.queryForObject(
                "INSERT INTO features (parent_feature_id, level, description, name, kind) VALUES (?, 1, 'd', 'Archery', 'OPTION') RETURNING id",
                Long.class, choice);

        MigrationTestSupport.flyway(db).load().migrate();

        // Every new or re-added CHECK on features is NOT VALID; validating it
        // proves the existing rows satisfy it.
        for (String constraint : List.of("features_single_owner", "features_option_has_parent",
                "features_parent_only_option_or_choice", "features_selection_type_check",
                "features_selection_type_on_choice", "features_ability_purpose_check")) {
            jdbc.execute("ALTER TABLE features VALIDATE CONSTRAINT " + constraint);
        }
        // Existing CHOICE rows are Options Selections; nothing else has a type.
        assertThat(jdbc.queryForObject("SELECT selection_type FROM features WHERE id = ?", String.class, choice))
                .isEqualTo("OPTIONS");
        assertThat(jdbc.queryForList("SELECT selection_type FROM features WHERE id IN (?, ?)", String.class,
                granted, option)).containsOnlyNulls();
        assertThat(jdbc.queryForObject("SELECT allow_repeat FROM features WHERE id = ?", Boolean.class, granted))
                .isFalse();

        long feat = jdbc.queryForObject(
                "INSERT INTO feats (campaign_id, name) VALUES (1, 'Alert F') RETURNING id", Long.class);
        long spellList = jdbc.queryForObject(
                "INSERT INTO features (feat_id, level, description, name, kind, selection_type) "
                        + "VALUES (?, 1, 'd', 'Spell List', 'CHOICE', 'OPTIONS') RETURNING id",
                Long.class, feat);
        long wizard = jdbc.queryForObject(
                "INSERT INTO features (parent_feature_id, level, description, name, kind) VALUES (?, 1, 'd', 'Wizard', 'OPTION') RETURNING id",
                Long.class, spellList);
        // D6: a Selection nested under an option.
        long cantrips = jdbc.queryForObject(
                "INSERT INTO features (parent_feature_id, level, description, name, kind, selection_type, spell_level, spell_class_id) "
                        + "VALUES (?, 1, 'd', 'Cantrips', 'CHOICE', 'SPELLS', 0, ?) RETURNING id",
                Long.class, wizard, classId);
        long increase = jdbc.queryForObject(
                "INSERT INTO features (feat_id, level, description, name, kind, selection_type, ability_purpose, allow_repeat) "
                        + "VALUES (?, 1, 'd', 'Increase', 'CHOICE', 'ABILITY', 'SCORE_INCREASE', true) RETURNING id",
                Long.class, feat);
        jdbc.update("INSERT INTO feature_selection_abilities (feature_id, ability) VALUES (?, 'CON')", increase);
        long spell = jdbc.queryForObject("""
                INSERT INTO spells (casting_time_amount, concentration, duration, material_component,
                    ritual, somatic_component, verbal_component, level)
                VALUES (1, false, 0, false, false, false, false, 0) RETURNING id
                """, Long.class);

        // a feature with a class AND a feat owner
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO features (class_id, feat_id, level, description, name) VALUES (?, ?, 1, 'd', 'x')", classId, feat))
                .isInstanceOf(DataIntegrityViolationException.class);
        // an OPTION without a parent
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO features (feat_id, level, description, name, kind) VALUES (?, 1, 'd', 'x', 'OPTION')", feat))
                .isInstanceOf(DataIntegrityViolationException.class);
        // a GRANTED feature with a parent
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO features (parent_feature_id, level, description, name) VALUES (?, 1, 'd', 'x')", wizard))
                .isInstanceOf(DataIntegrityViolationException.class);
        // a CHOICE without a selection type, and a GRANTED feature with one
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO features (feat_id, level, description, name, kind) VALUES (?, 1, 'd', 'x', 'CHOICE')", feat))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO features (feat_id, level, description, name, selection_type) VALUES (?, 1, 'd', 'x', 'OPTIONS')", feat))
                .isInstanceOf(DataIntegrityViolationException.class);
        // unknown enum values
        assertThatThrownBy(() -> jdbc.update("UPDATE features SET selection_type = 'FEATS' WHERE id = ?", spellList))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("UPDATE features SET ability_purpose = 'HEALING' WHERE id = ?", increase))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO feature_selection_abilities (feature_id, ability) VALUES (?, 'LUCK')", increase))
                .isInstanceOf(DataIntegrityViolationException.class);

        // D2: duplicate names within one scope, case/trim-insensitive
        jdbc.update("INSERT INTO feats (campaign_id, name) VALUES (NULL, 'Tough F')");
        assertThatThrownBy(() -> jdbc.update("INSERT INTO feats (campaign_id, name) VALUES (NULL, '  tough f ')"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("INSERT INTO feats (campaign_id, name) VALUES (1, 'ALERT F')"))
                .isInstanceOf(DataIntegrityViolationException.class);
        // another campaign may reuse a name; homebrew-vs-global is the service's check
        jdbc.update("INSERT INTO feats (campaign_id, name) VALUES (2, 'Alert F')");
        jdbc.update("INSERT INTO feats (campaign_id, name) VALUES (1, 'Tough F')");
        // source_key only on globals (D3)
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO feats (campaign_id, name, source_key) VALUES (1, 'Keyed F', 'keyed-f')"))
                .isInstanceOf(DataIntegrityViolationException.class);

        // D9: prerequisites
        long prerequisite = jdbc.queryForObject(
                "INSERT INTO feat_prerequisites (feat_id, position, type, value) VALUES (?, 0, 'MIN_ABILITY', 13) RETURNING id",
                Long.class, feat);
        jdbc.update("INSERT INTO feat_prerequisite_abilities (prerequisite_id, ability) VALUES (?, 'STR'), (?, 'DEX')",
                prerequisite, prerequisite);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO feat_prerequisites (feat_id, position, type) VALUES (?, 1, 'RACE')", feat))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO feat_prerequisites (feat_id, position, type, required_feat_id) VALUES (?, 1, 'FEAT', ?)", feat, feat))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO feat_prerequisites (feat_id, position, type, proficiency_category) VALUES (?, 1, 'PROFICIENCY', 'LANGUAGE')", feat))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO feat_prerequisite_abilities (prerequisite_id, ability) VALUES (?, 'LUCK')", prerequisite))
                .isInstanceOf(DataIntegrityViolationException.class);

        // D10/D11: a character's feats and picks
        long character = jdbc.queryForObject("""
                INSERT INTO characters (campaign_id, owner_id, name, heroic_inspiration, manual_review,
                    saving_throw_strength_proficient, saving_throw_dexterity_proficient,
                    saving_throw_constitution_proficient, saving_throw_intelligence_proficient,
                    saving_throw_wisdom_proficient, saving_throw_charisma_proficient)
                VALUES (1, 5, 'Pip', false, false, false, false, false, false, false, false)
                RETURNING id
                """, Long.class);
        long row = jdbc.queryForObject(
                "INSERT INTO character_feats (character_id, feat_name, feat_id, position) VALUES (?, 'Alert', ?, 0) RETURNING id",
                Long.class, character, feat);
        // no unique constraint: a repeatable feat appears twice; an unmatched one has no link
        jdbc.update("INSERT INTO character_feats (character_id, feat_name, feat_id, position) VALUES (?, 'Alert', ?, 1)",
                character, feat);
        jdbc.update("INSERT INTO character_feats (character_id, feat_name, position) VALUES (?, 'Halfling Origin', 2)",
                character);

        jdbc.update("INSERT INTO character_feat_picks (character_feat_id, selection_feature_id, option_feature_id) VALUES (?, ?, ?)",
                row, spellList, wizard);
        jdbc.update("INSERT INTO character_feat_picks (character_feat_id, selection_feature_id, spell_id) VALUES (?, ?, ?)",
                row, cantrips, spell);
        // the same ability twice is allowed (D7 allow_repeat) ...
        jdbc.update("INSERT INTO character_feat_picks (character_feat_id, selection_feature_id, ability) VALUES (?, ?, 'CON')",
                row, increase);
        jdbc.update("INSERT INTO character_feat_picks (character_feat_id, selection_feature_id, ability) VALUES (?, ?, 'CON')",
                row, increase);
        // ... the same option or spell twice is not
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO character_feat_picks (character_feat_id, selection_feature_id, option_feature_id) VALUES (?, ?, ?)",
                row, spellList, wizard))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO character_feat_picks (character_feat_id, selection_feature_id, spell_id) VALUES (?, ?, ?)",
                row, cantrips, spell))
                .isInstanceOf(DataIntegrityViolationException.class);
        // a pick with two values, or with none, or an unknown ability
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO character_feat_picks (character_feat_id, selection_feature_id, ability, spell_id) VALUES (?, ?, 'CON', ?)",
                row, cantrips, spell))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO character_feat_picks (character_feat_id, selection_feature_id) VALUES (?, ?)", row, increase))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO character_feat_picks (character_feat_id, selection_feature_id, ability) VALUES (?, ?, 'LUCK')",
                row, increase))
                .isInstanceOf(DataIntegrityViolationException.class);

        // D20 safety nets: a picked spell or part, and a linked feat, can't be deleted
        assertThatThrownBy(() -> jdbc.update("DELETE FROM spells WHERE id = ?", spell))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("DELETE FROM features WHERE id = ?", cantrips))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("DELETE FROM feats WHERE id = ?", feat))
                .isInstanceOf(DataIntegrityViolationException.class);

        // deleting the character removes its feats and their picks
        jdbc.update("DELETE FROM characters WHERE id = ?", character);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM character_feats", Long.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM character_feat_picks", Long.class)).isZero();

        // Every new FK column is indexed.
        assertThat(jdbc.queryForList(
                "SELECT indexname FROM pg_indexes WHERE schemaname = current_schema() AND indexname IN "
                        + "('features_feat_id_idx', 'features_spell_class_id_idx', 'feats_campaign_id_idx', "
                        + "'feat_prerequisites_feat_id_idx', 'feat_prerequisites_required_feat_id_idx', "
                        + "'character_feats_character_id_idx', 'character_feats_feat_id_idx', "
                        + "'character_feat_picks_character_feat_id_idx', 'character_feat_picks_selection_feature_id_idx', "
                        + "'character_feat_picks_option_feature_id_idx', 'character_feat_picks_spell_id_idx')", String.class))
                .containsExactlyInAnyOrder("features_feat_id_idx", "features_spell_class_id_idx", "feats_campaign_id_idx",
                        "feat_prerequisites_feat_id_idx", "feat_prerequisites_required_feat_id_idx",
                        "character_feats_character_id_idx", "character_feats_feat_id_idx",
                        "character_feat_picks_character_feat_id_idx", "character_feat_picks_selection_feature_id_idx",
                        "character_feat_picks_option_feature_id_idx", "character_feat_picks_spell_id_idx");
    }
}
