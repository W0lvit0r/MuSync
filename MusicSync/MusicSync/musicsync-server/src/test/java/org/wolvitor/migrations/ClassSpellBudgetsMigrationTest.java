package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// V24: class_spell_budgets holds one seeded row per (class_definition_id,
// class_level) -- id, a FK to class_definitions, class_level, and the two
// nullable count columns cantrips_known/spells_known. Nullable on purpose:
// spells_known is null for prepared casters (they compute their count
// instead of reading it), and either column is null outright for a class
// with no seeded row at all, which the view must read as "unknown" rather
// than a guessed zero. See ClassSpellBudget/ClassSpellBudgetSeeder.
@Testcontainers(disabledWithoutDocker = true)
class ClassSpellBudgetsMigrationTest {

    @Test
    void tableExistsWithItsColumnsAndRejectsADuplicateClassAndLevel() {
        DataSource db = PostgresTestContainer.newDatabase("class_spell_budgets");
        // V28 merges class_definitions into classes; this test covers the V23/V24
        // schema, so it stops at V27.
        MigrationTestSupport.flyway(db).target("27").load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        // The migration test drives Flyway directly, not the Spring context,
        // so ClassDefinitionSeeder (an ApplicationReadyEvent listener) never
        // runs here -- insert a row of our own rather than relying on it.
        Long classDefinitionId = jdbc.queryForObject(
                "INSERT INTO class_definitions (name, hit_die) VALUES ('Wizard', 'D6') RETURNING id", Long.class);

        Long budgetId = jdbc.queryForObject(
                "INSERT INTO class_spell_budgets (class_definition_id, class_level, cantrips_known, spells_known) "
                        + "VALUES (?, 10, 5, NULL) RETURNING id",
                Long.class, classDefinitionId);

        assertThat(jdbc.queryForObject(
                "SELECT class_level FROM class_spell_budgets WHERE id = ?", Integer.class, budgetId))
                .isEqualTo(10);
        assertThat(jdbc.queryForObject(
                "SELECT cantrips_known FROM class_spell_budgets WHERE id = ?", Integer.class, budgetId))
                .isEqualTo(5);
        assertThat(jdbc.queryForObject(
                "SELECT spells_known FROM class_spell_budgets WHERE id = ?", Integer.class, budgetId))
                .isNull();

        // The unique constraint on (class_definition_id, class_level) --
        // this is the whole point of the migration test per Ruling C: a
        // second row for the same class and level must be rejected.
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO class_spell_budgets (class_definition_id, class_level, cantrips_known, spells_known) "
                        + "VALUES (?, 10, 5, NULL)",
                classDefinitionId))
                .isInstanceOf(DataIntegrityViolationException.class);

        // A different level for the same class is fine -- the constraint is
        // on the pair, not on class_definition_id alone.
        jdbc.update(
                "INSERT INTO class_spell_budgets (class_definition_id, class_level, cantrips_known, spells_known) "
                        + "VALUES (?, 11, 5, NULL)",
                classDefinitionId);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM class_spell_budgets WHERE class_definition_id = ?", Integer.class,
                classDefinitionId))
                .isEqualTo(2);
    }
}
