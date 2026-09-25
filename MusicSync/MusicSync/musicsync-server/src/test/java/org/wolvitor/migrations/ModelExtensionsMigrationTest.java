package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// V32 (seeding spec D3-D7, D13): uses formulas, use rows, costs, damage
// scaling rows, selection extensions, subclass caster progression,
// subclass-scoped budgets, feature source keys.
@Testcontainers(disabledWithoutDocker = true)
class ModelExtensionsMigrationTest {

    @Test
    void maxUsesDataMigratedToFlatFormula() {
        DataSource db = PostgresTestContainer.newDatabase("model_extensions_max_uses");
        MigrationTestSupport.flyway(db).target("31").load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        long classId = insertClass(jdbc, "Fighter M");
        long limitedFeature = jdbc.queryForObject(
                "INSERT INTO features (class_id, level, description, name, max_uses, regain_at) "
                        + "VALUES (?, 1, 'd', 'Second Wind', 3, 'LONG_REST') RETURNING id",
                Long.class, classId);
        long passiveFeature = jdbc.queryForObject(
                "INSERT INTO features (class_id, level, description, name) VALUES (?, 1, 'd', 'Unarmored Defense') RETURNING id",
                Long.class, classId);

        MigrationTestSupport.flyway(db).load().migrate();

        assertThat(jdbc.queryForObject("SELECT uses_source FROM features WHERE id = ?", String.class, limitedFeature))
                .isEqualTo("FLAT");
        assertThat(jdbc.queryForObject("SELECT uses_flat FROM features WHERE id = ?", Integer.class, limitedFeature))
                .isEqualTo(3);
        // A feature that never had max_uses gets no formula either.
        assertThat(jdbc.queryForObject("SELECT uses_source FROM features WHERE id = ?", String.class, passiveFeature))
                .isNull();

        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM information_schema.columns WHERE table_name = 'features' AND column_name = 'max_uses'",
                Integer.class))
                .isZero();
    }

    @Test
    void featureUseRowsUniquePerLevel() {
        DataSource db = PostgresTestContainer.newDatabase("model_extensions_use_rows");
        MigrationTestSupport.flyway(db).load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        long classId = insertClass(jdbc, "Fighter R");
        long featureId = insertFeature(jdbc, classId, "Indomitable");

        jdbc.update("INSERT INTO feature_use_rows (feature_id, level, max_uses) VALUES (?, 3, 1)", featureId);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO feature_use_rows (feature_id, level, max_uses) VALUES (?, 3, 2)", featureId))
                .isInstanceOf(DataIntegrityViolationException.class);

        // null = unlimited, and a different level doesn't collide with the unique key.
        jdbc.update("INSERT INTO feature_use_rows (feature_id, level, max_uses) VALUES (?, 5, NULL)", featureId);
        assertThat(jdbc.queryForObject(
                "SELECT max_uses FROM feature_use_rows WHERE feature_id = ? AND level = 5", Integer.class, featureId))
                .isNull();
    }

    @Test
    void useCostDefaultsToOne() {
        DataSource db = PostgresTestContainer.newDatabase("model_extensions_use_cost");
        MigrationTestSupport.flyway(db).load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        long classId = insertClass(jdbc, "Fighter C");
        long featureId = insertFeature(jdbc, classId, "Action Surge");
        long actionId = jdbc.queryForObject(
                "INSERT INTO actions (feature_id, attack, name) VALUES (?, false, 'Extra Action') RETURNING id",
                Long.class, featureId);
        long spellEffectId = jdbc.queryForObject(
                "INSERT INTO spell_effects (access_type) VALUES ('PERMANENT') RETURNING id", Long.class);

        assertThat(jdbc.queryForObject("SELECT use_cost FROM actions WHERE id = ?", Integer.class, actionId))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT use_cost FROM spell_effects WHERE id = ?", Integer.class, spellEffectId))
                .isEqualTo(1);

        assertThatThrownBy(() -> jdbc.update("UPDATE actions SET use_cost = 0 WHERE id = ?", actionId))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("UPDATE spell_effects SET use_cost = 0 WHERE id = ?", spellEffectId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void damageScalingRowsUniquePerLevel() {
        DataSource db = PostgresTestContainer.newDatabase("model_extensions_damage_scaling");
        MigrationTestSupport.flyway(db).load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        long classId = insertClass(jdbc, "Fighter D");
        long featureId = insertFeature(jdbc, classId, "Extra Attack");
        long actionId = jdbc.queryForObject(
                "INSERT INTO actions (feature_id, attack, name) VALUES (?, true, 'Slash') RETURNING id",
                Long.class, featureId);
        long damageId = jdbc.queryForObject(
                "INSERT INTO damages (amount, action_id) VALUES (1, ?) RETURNING id", Long.class, actionId);

        jdbc.update("INSERT INTO damage_scaling_rows (damage_id, class_level, amount) VALUES (?, 5, 3)", damageId);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO damage_scaling_rows (damage_id, class_level, amount) VALUES (?, 5, 4)", damageId))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO damage_scaling_rows (damage_id, class_level, amount) VALUES (?, 0, 1)", damageId))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO damage_scaling_rows (damage_id, class_level, amount) VALUES (?, 21, 1)", damageId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void selectionChecksExtended() {
        DataSource db = PostgresTestContainer.newDatabase("model_extensions_selection");
        MigrationTestSupport.flyway(db).load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        long classId = insertClass(jdbc, "Rogue S");

        long proficiencyFeature = jdbc.queryForObject("""
                INSERT INTO features (class_id, level, description, name, kind, selection_type, proficiency_category)
                VALUES (?, 1, 'd', 'Skill Pick', 'CHOICE', 'PROFICIENCY', 'SKILL') RETURNING id
                """, Long.class, classId);
        assertThat(jdbc.queryForObject(
                "SELECT proficiency_category FROM features WHERE id = ?", String.class, proficiencyFeature))
                .isEqualTo("SKILL");

        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO features (class_id, level, description, name, kind, selection_type, proficiency_category)
                VALUES (?, 1, 'd', 'Bad Pick', 'CHOICE', 'PROFICIENCY', 'DANCE')
                """, classId))
                .isInstanceOf(DataIntegrityViolationException.class);

        long featFeature = jdbc.queryForObject("""
                INSERT INTO features (class_id, level, description, name, kind, selection_type)
                VALUES (?, 1, 'd', 'Feat Pick', 'CHOICE', 'FEAT') RETURNING id
                """, Long.class, classId);
        assertThat(jdbc.queryForObject("SELECT selection_type FROM features WHERE id = ?", String.class, featFeature))
                .isEqualTo("FEAT");
    }

    @Test
    void subclassCasterProgressionCheck() {
        DataSource db = PostgresTestContainer.newDatabase("model_extensions_caster_progression");
        MigrationTestSupport.flyway(db).load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        long classId = insertClass(jdbc, "Wizard P");
        long subclassId = jdbc.queryForObject(
                "INSERT INTO subclasses (class_id, name, caster_progression) VALUES (?, 'School of Evocation', 'THIRD') RETURNING id",
                Long.class, classId);
        assertThat(jdbc.queryForObject("SELECT caster_progression FROM subclasses WHERE id = ?", String.class, subclassId))
                .isEqualTo("THIRD");

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO subclasses (class_id, name, caster_progression) VALUES (?, 'Bad Tradition', 'FOURTH')", classId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void budgetPartialUniqueIndexes() {
        DataSource db = PostgresTestContainer.newDatabase("model_extensions_budgets");
        MigrationTestSupport.flyway(db).load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        long classId = insertClass(jdbc, "Cleric B");
        long subclassId = jdbc.queryForObject(
                "INSERT INTO subclasses (class_id, name) VALUES (?, 'Life Domain') RETURNING id", Long.class, classId);

        // class A, level 3, subclass NULL -- a second collides with the first.
        jdbc.update("INSERT INTO class_spell_budgets (class_id, class_level) VALUES (?, 3)", classId);
        assertThatThrownBy(() -> jdbc.update("INSERT INTO class_spell_budgets (class_id, class_level) VALUES (?, 3)", classId))
                .isInstanceOf(DataIntegrityViolationException.class);

        // class A, level 3, subclass S -- coexists with the subclass-NULL row above,
        // and a second one for the same subclass collides.
        jdbc.update("INSERT INTO class_spell_budgets (class_id, subclass_id, class_level) VALUES (?, ?, 3)", classId, subclassId);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO class_spell_budgets (class_id, subclass_id, class_level) VALUES (?, ?, 3)", classId, subclassId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void featureSourceKeyUniqueWhenSet() {
        DataSource db = PostgresTestContainer.newDatabase("model_extensions_source_key");
        MigrationTestSupport.flyway(db).load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        long classId = insertClass(jdbc, "Barbarian K");
        jdbc.update(
                "INSERT INTO features (class_id, level, description, name, source_key) VALUES (?, 1, 'd', 'Rage', 'barbarian.rage')",
                classId);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO features (class_id, level, description, name, source_key) VALUES (?, 1, 'd', 'Rage 2', 'barbarian.rage')",
                classId))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Two NULL source_keys don't collide -- the unique index is partial.
        jdbc.update("INSERT INTO features (class_id, level, description, name) VALUES (?, 1, 'd', 'No Key A')", classId);
        jdbc.update("INSERT INTO features (class_id, level, description, name) VALUES (?, 1, 'd', 'No Key B')", classId);
    }

    private static long insertClass(JdbcTemplate jdbc, String name) {
        return jdbc.queryForObject("INSERT INTO classes (campaign_id, name) VALUES (1, ?) RETURNING id", Long.class, name);
    }

    private static long insertFeature(JdbcTemplate jdbc, long classId, String name) {
        return jdbc.queryForObject(
                "INSERT INTO features (class_id, level, description, name) VALUES (?, 1, 'd', ?) RETURNING id",
                Long.class, classId, name);
    }
}
