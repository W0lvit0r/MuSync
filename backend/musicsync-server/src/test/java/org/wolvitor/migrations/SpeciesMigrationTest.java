package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// V30: species, species-owned features and the character species link.
@Testcontainers(disabledWithoutDocker = true)
class SpeciesMigrationTest {

    @Test
    void existingFeaturesKeepOneOwnerAndTheNewConstraintsHold() {
        DataSource db = PostgresTestContainer.newDatabase("species_v30");
        MigrationTestSupport.flyway(db).target("29").load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        long classId = jdbc.queryForObject(
                "INSERT INTO classes (campaign_id, name) VALUES (1, 'Fighter S') RETURNING id", Long.class);
        long oldFeature = jdbc.queryForObject(
                "INSERT INTO features (class_id, level, description, name) VALUES (?, 1, 'd', 'Second Wind') RETURNING id",
                Long.class, classId);

        MigrationTestSupport.flyway(db).load().migrate();

        // The re-added owner check still accepts the existing row once validated.
        jdbc.execute("ALTER TABLE features VALIDATE CONSTRAINT features_single_owner");
        assertThat(jdbc.queryForObject("SELECT species_id FROM features WHERE id = ?", Long.class, oldFeature)).isNull();

        long halfling = jdbc.queryForObject(
                "INSERT INTO species (campaign_id, name, creature_type) VALUES (1, 'Halfling S', 'HUMANOID') RETURNING id",
                Long.class);
        long lightfoot = jdbc.queryForObject(
                "INSERT INTO species (campaign_id, parent_id, name) VALUES (1, ?, 'Lightfoot S') RETURNING id",
                Long.class, halfling);
        jdbc.update("INSERT INTO species_sizes (species_id, size) VALUES (?, 'SMALL')", lightfoot);
        jdbc.update("INSERT INTO species_spellcasting_abilities (species_id, ability) VALUES (?, 'CHA')", lightfoot);
        jdbc.update("INSERT INTO features (species_id, level, description, name) VALUES (?, 1, 'd', 'Lucky')", lightfoot);
        jdbc.update("INSERT INTO species (campaign_id, name) VALUES (NULL, 'Elf S')");

        // a feature with a class AND a species owner
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO features (class_id, species_id, level, description, name) VALUES (?, ?, 1, 'd', 'x')",
                classId, lightfoot))
                .isInstanceOf(DataIntegrityViolationException.class);
        // a species can't be its own parent
        assertThatThrownBy(() -> jdbc.update("UPDATE species SET parent_id = id WHERE id = ?", halfling))
                .isInstanceOf(DataIntegrityViolationException.class);
        // duplicate homebrew name in one campaign, case/trim-insensitive
        assertThatThrownBy(() -> jdbc.update("INSERT INTO species (campaign_id, name) VALUES (1, '  halfling s ')"))
                .isInstanceOf(DataIntegrityViolationException.class);
        // duplicate global name
        assertThatThrownBy(() -> jdbc.update("INSERT INTO species (campaign_id, name) VALUES (NULL, 'ELF S')"))
                .isInstanceOf(DataIntegrityViolationException.class);
        // the same homebrew name in another campaign is fine
        jdbc.update("INSERT INTO species (campaign_id, name) VALUES (2, 'Halfling S')");
        // unknown enum values
        assertThatThrownBy(() -> jdbc.update("INSERT INTO species_sizes (species_id, size) VALUES (?, 'COLOSSAL')", lightfoot))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("UPDATE species SET creature_type = 'ROBOT' WHERE id = ?", lightfoot))
                .isInstanceOf(DataIntegrityViolationException.class);
        // a parent with subspecies can't be deleted
        assertThatThrownBy(() -> jdbc.update("DELETE FROM species WHERE id = ?", halfling))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThat(jdbc.queryForList(
                "SELECT indexname FROM pg_indexes WHERE schemaname = current_schema() AND indexname IN "
                        + "('features_species_id_idx', 'characters_species_id_idx', 'species_parent_id_idx', "
                        + "'species_campaign_id_idx')", String.class))
                .containsExactlyInAnyOrder("features_species_id_idx", "characters_species_id_idx",
                        "species_parent_id_idx", "species_campaign_id_idx");
    }
}
