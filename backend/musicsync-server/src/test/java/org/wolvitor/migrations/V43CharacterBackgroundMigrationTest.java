package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// V43: a character's link to a background, its replacement rows, and the flag
// on inventory rows a background granted.
@Testcontainers(disabledWithoutDocker = true)
class V43CharacterBackgroundMigrationTest {

    private JdbcTemplate jdbc;
    private DataSource db;

    private void migrate(String name) {
        db = PostgresTestContainer.newDatabase(name);
        MigrationTestSupport.flyway(db).load().migrate();
        jdbc = new JdbcTemplate(db);
    }

    private Long background(String name) {
        return jdbc.queryForObject(
                "INSERT INTO backgrounds (campaign_id, name) VALUES (1, ?) RETURNING id", Long.class, name);
    }

    private Long character() {
        return jdbc.queryForObject("""
                INSERT INTO characters (campaign_id, owner_id, name, heroic_inspiration, manual_review,
                    saving_throw_strength_proficient, saving_throw_dexterity_proficient,
                    saving_throw_constitution_proficient, saving_throw_intelligence_proficient,
                    saving_throw_wisdom_proficient, saving_throw_charisma_proficient)
                VALUES (1, 5, 'V43', false, false, false, false, false, false, false, false)
                RETURNING id
                """, Long.class);
    }

    private Long skill(String name) {
        return jdbc.queryForObject(
                "INSERT INTO skill_definitions (main_ability, name) VALUES ('WIS', ?) RETURNING id", Long.class, name);
    }

    @Test
    void columnsExist() {
        migrate("v43_columns");
        Long bg = background("Acolyte");
        Long character = character();

        jdbc.update("UPDATE characters SET background_id = ? WHERE id = ?", bg, character);

        assertThat(jdbc.queryForObject("SELECT background_id FROM characters WHERE id = ?", Long.class, character))
                .isEqualTo(bg);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM information_schema.tables WHERE table_name = 'character_background_replacements'",
                Integer.class)).isEqualTo(1);
    }

    @Test
    void deletingALinkedBackgroundFails() {
        migrate("v43_restrict");
        Long bg = background("Acolyte");
        Long character = character();
        jdbc.update("UPDATE characters SET background_id = ? WHERE id = ?", bg, character);

        assertThatThrownBy(() -> jdbc.update("DELETE FROM backgrounds WHERE id = ?", bg))
                .isInstanceOf(DataIntegrityViolationException.class);

        jdbc.update("UPDATE characters SET background_id = NULL WHERE id = ?", character);
        jdbc.update("DELETE FROM backgrounds WHERE id = ?", bg);
    }

    @Test
    void deletingACharacterCascadesItsReplacements() {
        migrate("v43_cascade");
        Long character = character();
        jdbc.update("INSERT INTO character_background_replacements (character_id, replaced_tool, replacement_tool) "
                + "VALUES (?, 'LUTE', 'FLUTE')", character);

        jdbc.update("DELETE FROM characters WHERE id = ?", character);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM character_background_replacements", Integer.class))
                .isZero();
    }

    @Test
    void aRowIsOneKindOnly() {
        migrate("v43_kind");
        Long character = character();
        Long insight = skill("V43 Insight");
        Long religion = skill("V43 Religion");
        String insert = "INSERT INTO character_background_replacements "
                + "(character_id, replaced_skill_id, replaced_tool, replacement_skill_id, replacement_tool) "
                + "VALUES (?, ?, ?, ?, ?)";

        // Both a skill and a tool replaced.
        assertThatThrownBy(() -> jdbc.update(insert, character, insight, "LUTE", religion, null))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("character_background_replacements_kind");
        // A skill replaced by a tool.
        assertThatThrownBy(() -> jdbc.update(insert, character, insight, null, null, "LUTE"))
                .isInstanceOf(DataIntegrityViolationException.class);
        // Nothing replaced.
        assertThatThrownBy(() -> jdbc.update(insert, character, null, null, religion, null))
                .isInstanceOf(DataIntegrityViolationException.class);

        jdbc.update(insert, character, insight, null, religion, null);
        jdbc.update(insert, character, null, "LUTE", null, "FLUTE");
    }

    @Test
    void existingInventoryRowsAreNotFromABackground() {
        db = PostgresTestContainer.newDatabase("v43_flag");
        MigrationTestSupport.flyway(db).target("42").load().migrate();
        jdbc = new JdbcTemplate(db);
        Long character = character();
        Long item = jdbc.queryForObject(
                "INSERT INTO catalog_items (name, category, rarity) VALUES ('Rope', 'GENERAL_ITEM', 'COMMON') RETURNING id",
                Long.class);
        Long row = jdbc.queryForObject("INSERT INTO inventory_items (campaign_id, character_id, catalog_item_id, quantity) "
                + "VALUES (1, ?, ?, 1) RETURNING id", Long.class, character, item);

        MigrationTestSupport.flyway(db).load().migrate();

        assertThat(jdbc.queryForObject("SELECT from_background FROM inventory_items WHERE id = ?", Boolean.class, row))
                .isFalse();
    }
}
