package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// V23: class_definitions and classes both gain a nullable caster_progression,
// restricted to the six CasterProgression members. class_definitions also
// gets a one-time backfill by name, so every environment that already held
// the 13 SRD rows before V23 (every deployed environment -- the seeder only
// inserts into an empty table) doesn't have every character reading as a
// non-caster. classes (homebrew) gets no such backfill: there's no SRD name
// to match a homebrew row against, and null already means "DM hasn't set
// this," which is the correct default there.
@Testcontainers(disabledWithoutDocker = true)
class CasterProgressionMigrationTest {

    @Test
    void columnExistsOnBothTablesAndIsRestrictedToTheSixProgressions() {
        DataSource db = PostgresTestContainer.newDatabase("caster_progression_check");
        // V28 merges class_definitions into classes; this test covers the V23/V24
        // schema, so it stops at V27.
        MigrationTestSupport.flyway(db).target("27").load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        // The migration test drives Flyway directly, not the Spring context,
        // so ClassDefinitionSeeder (an ApplicationReadyEvent listener) never
        // runs here -- insert a row of our own rather than relying on it.
        Long classDefinitionId = jdbc.queryForObject(
                "INSERT INTO class_definitions (name, hit_die) VALUES ('Wizard', 'D6') RETURNING id", Long.class);
        assertThat(jdbc.update(
                "UPDATE class_definitions SET caster_progression = 'FULL' WHERE id = ?", classDefinitionId))
                .isEqualTo(1);
        assertThatThrownBy(() -> jdbc.update(
                "UPDATE class_definitions SET caster_progression = 'LEGENDARY' WHERE id = ?", classDefinitionId))
                .isInstanceOf(DataIntegrityViolationException.class);

        Long characterClassId = jdbc.queryForObject(
                "INSERT INTO classes (campaign_id, name) VALUES (1, 'Runeblade') RETURNING id", Long.class);
        assertThat(jdbc.update(
                "UPDATE classes SET caster_progression = 'HALF' WHERE id = ?", characterClassId))
                .isEqualTo(1);
        assertThatThrownBy(() -> jdbc.update(
                "UPDATE classes SET caster_progression = 'LEGENDARY' WHERE id = ?", characterClassId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void preExistingClassDefinitionRowsAreBackfilledByNameAndUnrecognisedNamesStayNull() {
        DataSource db = PostgresTestContainer.newDatabase("caster_progression_backfill");
        MigrationTestSupport.flyway(db).target("22").load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        // A pre-existing SRD row, inserted before caster_progression exists
        // -- exactly the shape every deployed environment's Wizard row is
        // in the moment before V23 runs there.
        Long wizardId = jdbc.queryForObject(
                "INSERT INTO class_definitions (name, hit_die) VALUES ('Wizard', 'D6') RETURNING id", Long.class);
        Long warlockId = jdbc.queryForObject(
                "INSERT INTO class_definitions (name, hit_die) VALUES ('Warlock', 'D8') RETURNING id", Long.class);

        // A row whose name isn't one of the 13 the backfill's UPDATEs match
        // on -- the shape a homebrew-named class_definitions row (or any
        // future SRD addition not yet in V23's list) would have. It must
        // survive untouched and stay null, never guessed at.
        Long unrecognisedId = jdbc.queryForObject(
                "INSERT INTO class_definitions (name, hit_die) VALUES ('Bloodbinder', 'D8') RETURNING id", Long.class);

        // V28 merges class_definitions into classes; this test covers the V23/V24
        // schema, so it stops at V27.
        MigrationTestSupport.flyway(db).target("27").load().migrate();

        assertThat(jdbc.queryForObject(
                "SELECT caster_progression FROM class_definitions WHERE id = ?", String.class, wizardId))
                .isEqualTo("FULL");
        assertThat(jdbc.queryForObject(
                "SELECT caster_progression FROM class_definitions WHERE id = ?", String.class, warlockId))
                .isEqualTo("PACT");
        assertThat(jdbc.queryForObject(
                "SELECT caster_progression FROM class_definitions WHERE id = ?", String.class, unrecognisedId))
                .isNull();
    }

    @Test
    void theNullGuardedUpdateIdiomNeverOverwritesAProgressionAlreadySetToSomethingElse() {
        // Not an integration test of V23 -- that migration creates the
        // column and backfills it in one script, so there's no point in the
        // real migration where a value could already be set when the
        // backfill runs. This is a unit test of the "AND caster_progression
        // IS NULL" guard idiom itself: it replays V23's exact guarded
        // UPDATE shape by hand against a column added by a separate ALTER
        // TABLE, to prove the guard is load-bearing (an UPDATE without it
        // would clobber the hand-set value below). Treat it as documentation
        // of why the guard is there, not as coverage of V23 running twice.
        DataSource db = PostgresTestContainer.newDatabase("caster_progression_guard");
        MigrationTestSupport.flyway(db).target("22").load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);
        jdbc.execute("ALTER TABLE class_definitions ADD COLUMN caster_progression VARCHAR(255)");

        Long wizardId = jdbc.queryForObject(
                "INSERT INTO class_definitions (name, hit_die) VALUES ('Wizard', 'D6') RETURNING id", Long.class);
        jdbc.update("UPDATE class_definitions SET caster_progression = 'NONE' WHERE id = ?", wizardId);

        jdbc.update("UPDATE class_definitions SET caster_progression = 'FULL' "
                + "WHERE name = 'Wizard' AND caster_progression IS NULL");

        assertThat(jdbc.queryForObject(
                "SELECT caster_progression FROM class_definitions WHERE id = ?", String.class, wizardId))
                .isEqualTo("NONE");
    }
}
