package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;
import java.sql.Timestamp;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

// V27: character_spells gains two nullable columns, last_modified_by and
// last_modified_at, recording who last changed a prepared/known row and
// when. Nullable rather than backfilled: an existing row genuinely has no
// known last editor, and asserting one would be untrue. No foreign key to
// users -- a deleted user must not cascade into deleting a player's
// prepared spell, and the column is a historical fact rather than a live
// reference. Inert on its own: nothing reads or writes these columns until
// a later task widens CharacterSpellService's write routes.
@Testcontainers(disabledWithoutDocker = true)
class V27CharacterSpellAuditTrailTest {

    @Test
    void preExistingRowSurvivesMigrationWithBothColumnsNull() {
        DataSource db = PostgresTestContainer.newDatabase("character_spell_audit_trail_backfill");
        MigrationTestSupport.flyway(db).target("26").load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        long characterId = insertMinimalCharacter(jdbc);
        long spellId = insertMinimalSpell(jdbc);
        long characterSpellId = jdbc.queryForObject(
                "INSERT INTO character_spells (known, prepared, character_id, spell_id) VALUES (true, true, ?, ?) RETURNING id",
                Long.class, characterId, spellId);

        MigrationTestSupport.flyway(db).load().migrate();

        assertThat(jdbc.queryForObject(
                "SELECT last_modified_by FROM character_spells WHERE id = ?", Long.class, characterSpellId))
                .isNull();
        assertThat(jdbc.queryForObject(
                "SELECT last_modified_at FROM character_spells WHERE id = ?", Timestamp.class, characterSpellId))
                .isNull();
    }

    @Test
    void rowCanBeWrittenWithBothColumnsSetAndReadBack() {
        DataSource db = PostgresTestContainer.newDatabase("character_spell_audit_trail_readback");
        MigrationTestSupport.flyway(db).load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        long characterId = insertMinimalCharacter(jdbc);
        long spellId = insertMinimalSpell(jdbc);
        Instant modifiedAt = Instant.parse("2026-09-21T12:00:00Z");
        long characterSpellId = jdbc.queryForObject(
                "INSERT INTO character_spells (known, prepared, character_id, spell_id, last_modified_by, last_modified_at) "
                        + "VALUES (true, true, ?, ?, ?, ?) RETURNING id",
                Long.class, characterId, spellId, 42L, Timestamp.from(modifiedAt));

        assertThat(jdbc.queryForObject(
                "SELECT last_modified_by FROM character_spells WHERE id = ?", Long.class, characterSpellId))
                .isEqualTo(42L);
        assertThat(jdbc.queryForObject(
                "SELECT last_modified_at FROM character_spells WHERE id = ?", Timestamp.class, characterSpellId).toInstant())
                .isEqualTo(modifiedAt);
    }

    // Minimal insert satisfying characters' NOT NULL columns per
    // V1__baseline.sql -- same shape as CharacterSpellClassLinkMigrationTest's.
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

    // Minimal insert satisfying spells' NOT NULL columns -- same shape as
    // CharacterSpellClassLinkMigrationTest's.
    private static long insertMinimalSpell(JdbcTemplate jdbc) {
        return jdbc.queryForObject("""
                INSERT INTO spells (casting_time_amount, concentration, duration, material_component,
                    ritual, somatic_component, verbal_component, level)
                VALUES (1, false, 0, false, false, false, false, 3) RETURNING id
                """, Long.class);
    }
}
