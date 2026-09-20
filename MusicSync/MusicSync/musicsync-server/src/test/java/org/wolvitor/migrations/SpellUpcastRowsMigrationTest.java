package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// V26: introduces spell_upcast_rows (one row per level's worth of changes
// to a spell -- every column but spell_id/level is nullable, since a null
// column means "unchanged") and adds spells.target_count, the base target
// count an upcast row's own targetCount modifies. target_count is NOT NULL
// with a SQL DEFAULT of 1, so every pre-existing spell row (roughly 319 SRD
// spells from the Open5e import, present in every deployed environment)
// keeps reading as "targets one creature" rather than becoming null.
@Testcontainers(disabledWithoutDocker = true)
class SpellUpcastRowsMigrationTest {

    @Test
    void bothSchemaChangesExistAfterMigrating() {
        DataSource db = PostgresTestContainer.newDatabase("spell_upcast_rows_schema");
        MigrationTestSupport.flyway(db).load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        Long spellId = insertSpell(jdbc);

        jdbc.update("""
                INSERT INTO spell_upcast_rows (spell_id, level, die_amount, die_type)
                VALUES (?, 3, 8, 'D6')
                """, spellId);

        assertThat(jdbc.queryForObject(
                "SELECT die_amount FROM spell_upcast_rows WHERE spell_id = ?", Integer.class, spellId))
                .isEqualTo(8);
        assertThat(jdbc.queryForObject(
                "SELECT target_count FROM spells WHERE id = ?", Integer.class, spellId))
                .isEqualTo(1);
    }

    @Test
    void preExistingSpellRowsBackfillTargetCountToOne() {
        DataSource db = PostgresTestContainer.newDatabase("spell_upcast_rows_backfill");
        MigrationTestSupport.flyway(db).target("25").load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        // A pre-existing row, inserted before target_count exists -- exactly
        // the shape every deployed environment's SRD spells are in the
        // moment before V26 runs there.
        Long spellId = insertSpell(jdbc);

        MigrationTestSupport.flyway(db).load().migrate();

        assertThat(jdbc.queryForObject(
                "SELECT target_count FROM spells WHERE id = ?", Integer.class, spellId))
                .isEqualTo(1);
    }

    // The whole upcast feature rests on NULL meaning "unchanged" rather than
    // "zero"/"false". An insert that merely succeeds while omitting a column
    // proves that column isn't NOT-NULL-without-a-default, but it does NOT
    // prove the column doesn't have some other DEFAULT (e.g. a stray
    // `NOT NULL DEFAULT 0`) quietly turning "unchanged" into "zero" at the
    // SQL layer -- that only shows up by reading the value back. Same shape
    // as CasterProgressionMigrationTest's read-back-and-assert-null check
    // for `caster_progression`. Covers one column of each SQL type on this
    // table: INTEGER (flat_damage), BOOLEAN (concentration), and an
    // enum-backed VARCHAR (duration_unit).
    @Test
    void unsetColumnsReadBackAsNullRatherThanADefaultAcrossColumnTypes() {
        DataSource db = PostgresTestContainer.newDatabase("spell_upcast_rows_null_readback");
        MigrationTestSupport.flyway(db).load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        Long spellId = insertSpell(jdbc);

        // Sets only spell_id and level -- every other column is left unset,
        // exactly the shape a row that changes nothing but the die amount
        // at this level would have.
        jdbc.update("INSERT INTO spell_upcast_rows (spell_id, level) VALUES (?, 4)", spellId);

        assertThat(jdbc.queryForObject(
                "SELECT flat_damage FROM spell_upcast_rows WHERE spell_id = ?", Integer.class, spellId))
                .isNull();
        assertThat(jdbc.queryForObject(
                "SELECT concentration FROM spell_upcast_rows WHERE spell_id = ?", Boolean.class, spellId))
                .isNull();
        assertThat(jdbc.queryForObject(
                "SELECT duration_unit FROM spell_upcast_rows WHERE spell_id = ?", String.class, spellId))
                .isNull();
    }

    @Test
    void uniqueConstraintOnSpellAndLevelRejectsADuplicate() {
        DataSource db = PostgresTestContainer.newDatabase("spell_upcast_rows_unique");
        MigrationTestSupport.flyway(db).load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        Long spellId = insertSpell(jdbc);

        jdbc.update("INSERT INTO spell_upcast_rows (spell_id, level) VALUES (?, 5)", spellId);

        assertThatThrownBy(() ->
                jdbc.update("INSERT INTO spell_upcast_rows (spell_id, level) VALUES (?, 5)", spellId))
                .isInstanceOf(DataIntegrityViolationException.class);

        // A different level for the same spell is fine.
        jdbc.update("INSERT INTO spell_upcast_rows (spell_id, level) VALUES (?, 6)", spellId);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM spell_upcast_rows WHERE spell_id = ?", Integer.class, spellId))
                .isEqualTo(2);
    }

    private Long insertSpell(JdbcTemplate jdbc) {
        return jdbc.queryForObject("""
                INSERT INTO spells (casting_time_amount, concentration, duration, material_component,
                    ritual, somatic_component, verbal_component, level)
                VALUES (1, false, 0, false, false, false, false, 3) RETURNING id
                """, Long.class);
    }
}
