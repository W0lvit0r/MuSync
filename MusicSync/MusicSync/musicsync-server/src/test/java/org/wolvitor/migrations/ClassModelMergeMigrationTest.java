package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// V28 merges class_definitions into classes (the class-model-merge epic,
// D1-D5). Seeds a realistic pre-merge shape at V27 -- seeders never run in
// programmatic migration tests, so every row is inserted by hand -- then
// migrates and checks that every link lands on the expected class.
@Testcontainers(disabledWithoutDocker = true)
class ClassModelMergeMigrationTest {

    private static final long CAMPAIGN = 1L;
    private static final long OTHER_CAMPAIGN = 2L;

    @Test
    void mergesDefinitionsIntoClassesAndKeepsEveryLink() {
        DataSource db = PostgresTestContainer.newDatabase("class_model_merge");
        MigrationTestSupport.flyway(db).target("27").load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        long clericDef = defn(jdbc, "Cleric", "D8", "FULL");
        long wizardDef = defn(jdbc, "Wizard", "D6", "FULL");
        jdbc.update("INSERT INTO class_definition_main_abilities (class_definition_id, ability, ability_order) VALUES (?, 'WIS', 0)", clericDef);
        jdbc.update("INSERT INTO class_spell_budgets (class_definition_id, class_level, cantrips_known, spells_known) VALUES (?, 1, 3, NULL)", clericDef);
        jdbc.update("INSERT INTO class_spell_budgets (class_definition_id, class_level, cantrips_known, spells_known) VALUES (?, 2, 3, NULL)", clericDef);

        // Campaign 1: a homebrew "cleric " (collides with the global, odd case
        // and whitespace), a class already named "Cleric (Homebrew)" so the
        // rename must fall back to "(Homebrew 2)", and two "Runeblade"s.
        long homebrewCleric = homebrew(jdbc, CAMPAIGN, "cleric ", "HALF");
        long takenName = homebrew(jdbc, CAMPAIGN, "Cleric (Homebrew)", null);
        long runebladeOld = homebrew(jdbc, CAMPAIGN, "Runeblade", null);
        long runebladeNew = homebrew(jdbc, CAMPAIGN, "runeblade", null);
        // Campaign 2: an unrelated "Cleric" that gets the plain "(Homebrew)" name.
        long otherCleric = homebrew(jdbc, OTHER_CAMPAIGN, "Cleric", null);

        long character = insertCharacter(jdbc, CAMPAIGN, "Tess");
        long bothLinks = entry(jdbc, character, "Cleric", clericDef, homebrewCleric);
        long globalOnly = entry(jdbc, character, "Wizard", wizardDef, null);
        long nameOnly = entry(jdbc, character, " wizard", null, null);
        long nothing = entry(jdbc, character, "Blood Hunter", null, null);

        long list = jdbc.queryForObject(
                "INSERT INTO spell_lists (campaign_id, name) VALUES (?, 'Divine') RETURNING id", Long.class, CAMPAIGN);
        jdbc.update("INSERT INTO spell_list_global_classes (spell_list_id, class_definition_id) VALUES (?, ?)", list, clericDef);
        jdbc.update("INSERT INTO spell_list_global_classes (spell_list_id, class_definition_id) VALUES (?, ?)", list, clericDef);
        jdbc.update("INSERT INTO spell_list_homebrew_classes (spell_list_id, character_class_id) VALUES (?, ?)", list, homebrewCleric);

        MigrationTestSupport.flyway(db).load().migrate();

        long globalCleric = globalId(jdbc, "Cleric");
        long globalWizard = globalId(jdbc, "Wizard");

        // Globals carry the definition's rules and a source key.
        assertThat(jdbc.queryForObject("SELECT hit_die FROM classes WHERE id = ?", String.class, globalCleric)).isEqualTo("D8");
        assertThat(jdbc.queryForObject("SELECT source_key FROM classes WHERE id = ?", String.class, globalCleric)).isEqualTo("cleric");
        assertThat(abilities(jdbc, globalCleric)).containsExactly("WIS");
        assertThat(budgetLevels(jdbc, globalCleric)).containsExactly(1, 2);

        // D1 + D3: the colliding homebrew is renamed, copies the global's rules
        // and budgets, and replaces the global. The name was taken, so "(Homebrew 2)".
        assertThat(name(jdbc, homebrewCleric)).isEqualTo("cleric (Homebrew 2)");
        assertThat(jdbc.queryForObject("SELECT hit_die FROM classes WHERE id = ?", String.class, homebrewCleric)).isEqualTo("D8");
        assertThat(jdbc.queryForObject("SELECT caster_progression FROM classes WHERE id = ?", String.class, homebrewCleric)).isEqualTo("FULL");
        assertThat(abilities(jdbc, homebrewCleric)).containsExactly("WIS");
        assertThat(budgetLevels(jdbc, homebrewCleric)).containsExactly(1, 2);
        assertThat(jdbc.queryForObject("SELECT replaces_class_id FROM classes WHERE id = ?", Long.class, homebrewCleric)).isEqualTo(globalCleric);
        assertThat(name(jdbc, takenName)).isEqualTo("Cleric (Homebrew)");
        assertThat(name(jdbc, otherCleric)).isEqualTo("Cleric (Homebrew)");

        // D1: same-campaign duplicates -- the oldest keeps the name.
        assertThat(name(jdbc, runebladeOld)).isEqualTo("Runeblade");
        assertThat(name(jdbc, runebladeNew)).isEqualTo("runeblade (2)");

        // D2: both links -> the campaign class. Global only -> the global.
        // D5: name only -> resolved against globals. No match -> unlinked.
        assertThat(link(jdbc, bothLinks)).isEqualTo(homebrewCleric);
        assertThat(link(jdbc, globalOnly)).isEqualTo(globalWizard);
        assertThat(link(jdbc, nameOnly)).isEqualTo(globalWizard);
        assertThat(link(jdbc, nothing)).isNull();
        // D4: the imported name is kept.
        assertThat(jdbc.queryForObject("SELECT name FROM character_classes WHERE id = ?", String.class, bothLinks)).isEqualTo("Cleric");

        // Spell list: one table, duplicates collapsed. Not asserting order:
        // globalCleric is created by this migration (a high id) while
        // homebrewCleric was seeded before it (a low id), so "ORDER BY
        // class_id" does not sort them in declaration order.
        assertThat(jdbc.queryForList("SELECT class_id FROM spell_list_classes WHERE spell_list_id = ? ORDER BY class_id", Long.class, list))
                .containsExactlyInAnyOrder(globalCleric, homebrewCleric);

        // Old tables are gone.
        assertThat(jdbc.queryForObject("SELECT count(*) FROM information_schema.tables WHERE table_name IN "
                + "('class_definitions','class_definition_main_abilities','spell_list_global_classes','spell_list_homebrew_classes')", Integer.class))
                .isZero();
    }

    @Test
    void constraintsEnforceTheNamingRulesAndBlockDeletingALinkedClass() {
        DataSource db = PostgresTestContainer.newDatabase("class_model_merge_constraints");
        MigrationTestSupport.flyway(db).load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        long global = jdbc.queryForObject("INSERT INTO classes (campaign_id, name, source_key) VALUES (NULL, 'Cleric', 'cleric') RETURNING id", Long.class);
        assertThatThrownBy(() -> jdbc.update("INSERT INTO classes (campaign_id, name) VALUES (NULL, ' cleric')"))
                .isInstanceOf(DataIntegrityViolationException.class);

        long homebrew = homebrew(jdbc, CAMPAIGN, "Runeblade", null);
        assertThatThrownBy(() -> homebrew(jdbc, CAMPAIGN, "RUNEBLADE ", null))
                .isInstanceOf(DataIntegrityViolationException.class);
        homebrew(jdbc, OTHER_CAMPAIGN, "Runeblade", null);

        jdbc.update("UPDATE classes SET replaces_class_id = ? WHERE id = ?", global, homebrew);
        long second = homebrew(jdbc, CAMPAIGN, "Cleric (Homebrew)", null);
        assertThatThrownBy(() -> jdbc.update("UPDATE classes SET replaces_class_id = ? WHERE id = ?", global, second))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("UPDATE classes SET replaces_class_id = ? WHERE id = ?", global, global))
                .isInstanceOf(DataIntegrityViolationException.class);

        long character = insertCharacter(jdbc, CAMPAIGN, "Tess");
        entry(jdbc, character, "Runeblade", null, homebrew);
        jdbc.update("UPDATE classes SET replaces_class_id = NULL WHERE id = ?", homebrew);
        assertThatThrownBy(() -> jdbc.update("DELETE FROM classes WHERE id = ?", homebrew))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThatThrownBy(() -> jdbc.update("UPDATE classes SET hit_die = 'D7' WHERE id = ?", global))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesToRunWhenAClassRowAlreadyHasNoCampaign() {
        DataSource db = PostgresTestContainer.newDatabase("class_model_merge_precheck");
        MigrationTestSupport.flyway(db).target("27").load().migrate();
        new JdbcTemplate(db).update("INSERT INTO classes (campaign_id, name) VALUES (NULL, 'Orphan')");

        assertThatThrownBy(() -> MigrationTestSupport.flyway(db).load().migrate())
                .hasMessageContaining("campaign_id NULL");
    }

    private static long defn(JdbcTemplate jdbc, String name, String hitDie, String progression) {
        return jdbc.queryForObject("INSERT INTO class_definitions (name, hit_die, caster_progression) VALUES (?, ?, ?) RETURNING id",
                Long.class, name, hitDie, progression);
    }

    private static long homebrew(JdbcTemplate jdbc, long campaignId, String name, String progression) {
        return jdbc.queryForObject("INSERT INTO classes (campaign_id, name, caster_progression) VALUES (?, ?, ?) RETURNING id",
                Long.class, campaignId, name, progression);
    }

    private static long entry(JdbcTemplate jdbc, long characterId, String name, Long definitionId, Long classId) {
        // After V28 the class_definition_id column is gone; only pass one when seeding at V27.
        return definitionId == null
                ? jdbc.queryForObject("INSERT INTO character_classes (character_id, name, level, class_id) VALUES (?, ?, 3, ?) RETURNING id",
                        Long.class, characterId, name, classId)
                : jdbc.queryForObject("INSERT INTO character_classes (character_id, name, level, class_definition_id, class_id) VALUES (?, ?, 3, ?, ?) RETURNING id",
                        Long.class, characterId, name, definitionId, classId);
    }

    private static long globalId(JdbcTemplate jdbc, String name) {
        return jdbc.queryForObject("SELECT id FROM classes WHERE campaign_id IS NULL AND name = ?", Long.class, name);
    }

    private static String name(JdbcTemplate jdbc, long classId) {
        return jdbc.queryForObject("SELECT name FROM classes WHERE id = ?", String.class, classId);
    }

    private static Long link(JdbcTemplate jdbc, long entryId) {
        return jdbc.queryForObject("SELECT class_id FROM character_classes WHERE id = ?", Long.class, entryId);
    }

    private static List<String> abilities(JdbcTemplate jdbc, long classId) {
        return jdbc.queryForList("SELECT ability FROM class_main_abilities WHERE class_id = ? ORDER BY ability_order", String.class, classId);
    }

    private static List<Integer> budgetLevels(JdbcTemplate jdbc, long classId) {
        return jdbc.queryForList("SELECT class_level FROM class_spell_budgets WHERE class_id = ? ORDER BY class_level", Integer.class, classId);
    }

    // Minimal insert satisfying characters' NOT NULL columns per V1__baseline.sql:
    // heroic_inspiration, manual_review, and the six saving-throw proficiency
    // flags. Everything else on the table is nullable.
    private static long insertCharacter(JdbcTemplate jdbc, long campaignId, String name) {
        return jdbc.queryForObject("""
                INSERT INTO characters (campaign_id, name, heroic_inspiration, manual_review,
                    saving_throw_strength_proficient, saving_throw_dexterity_proficient,
                    saving_throw_constitution_proficient, saving_throw_intelligence_proficient,
                    saving_throw_wisdom_proficient, saving_throw_charisma_proficient)
                VALUES (?, ?, false, false, false, false, false, false, false, false)
                RETURNING id
                """, Long.class, campaignId, name);
    }
}
