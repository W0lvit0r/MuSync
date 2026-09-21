package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;

// BE-3: character_classes gains the parsed class name and a nullable FK to
// the campaign class that owns the Features.
@Testcontainers(disabledWithoutDocker = true)
class CharacterClassLinkMigrationTest {

    @Test
    void existingRowsSurviveWithBothColumnsNull() {
        DataSource db = PostgresTestContainer.newDatabase("character_class_link");
        MigrationTestSupport.flyway(db).target("16").load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);
        long characterId = insertMinimalCharacter(jdbc);
        long entryId = jdbc.queryForObject(
                "INSERT INTO character_classes (level, character_id) VALUES (3, ?) RETURNING id",
                Long.class, characterId);

        MigrationTestSupport.flyway(db).load().migrate();

        assertThat(jdbc.queryForObject("SELECT name FROM character_classes WHERE id = ?", String.class, entryId))
                .isNull();
        assertThat(jdbc.queryForObject("SELECT class_id FROM character_classes WHERE id = ?", Long.class, entryId))
                .isNull();
    }

    @Test
    void deletingTheCampaignClassNullsTheLinkAndKeepsTheCharacterEntry() {
        DataSource db = PostgresTestContainer.newDatabase("character_class_link_delete");
        // This test covers V17's ON DELETE SET NULL behaviour on
        // character_classes.class_id. V28 (D6) intentionally replaces that
        // FK with ON DELETE RESTRICT, so it stops at V27.
        MigrationTestSupport.flyway(db).target("27").load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);
        long characterId = insertMinimalCharacter(jdbc);
        long classId = jdbc.queryForObject(
                "INSERT INTO classes (campaign_id, name) VALUES (1, 'Barbarian') RETURNING id", Long.class);
        long entryId = jdbc.queryForObject(
                "INSERT INTO character_classes (level, character_id, name, class_id) VALUES (3, ?, 'Barbarian', ?) RETURNING id",
                Long.class, characterId, classId);

        jdbc.update("DELETE FROM classes WHERE id = ?", classId);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM character_classes WHERE id = ?", Integer.class, entryId))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT class_id FROM character_classes WHERE id = ?", Long.class, entryId))
                .isNull();
        assertThat(jdbc.queryForObject("SELECT name FROM character_classes WHERE id = ?", String.class, entryId))
                .isEqualTo("Barbarian");
    }

    // Minimal insert satisfying characters' NOT NULL columns per V1__baseline.sql:
    // heroic_inspiration, manual_review, and the five saving-throw proficiency
    // flags. Everything else on the table is nullable.
    private static long insertMinimalCharacter(JdbcTemplate jdbc) {
        return jdbc.queryForObject("""
                INSERT INTO characters (heroic_inspiration, manual_review,
                    saving_throw_strength_proficient, saving_throw_dexterity_proficient,
                    saving_throw_constitution_proficient, saving_throw_intelligence_proficient,
                    saving_throw_wisdom_proficient, saving_throw_charisma_proficient)
                VALUES (false, false, false, false, false, false, false, false)
                RETURNING id
                """, Long.class);
    }
}
