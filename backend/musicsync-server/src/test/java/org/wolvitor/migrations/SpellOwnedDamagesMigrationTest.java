package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// V21 (spell-owned damages): damages can now be owned by a Spell instead of
// only an Action -- the same dual-owner shape Action/Passive already use for
// feature vs catalogItem (V10). value_source and cast_quantity are NOT NULL
// with SQL DEFAULTs ('FLAT' / 1), so every pre-existing row keeps its old
// meaning without a data migration step. damages_single_owner is declared
// NOT VALID (V21:26-27), so pre-existing rows are grandfathered in and only
// new/updated rows are checked -- the same pattern ItemOwnedAbilitiesMigrationTest
// asserts for V10's actions_single_owner/passives_single_owner.
@Testcontainers(disabledWithoutDocker = true)
class SpellOwnedDamagesMigrationTest {

    @Test
    void preExistingRowsAreBackfilledAndSurviveWhileNewRowsAreHeldToExactlyOneOwner() {
        DataSource db = PostgresTestContainer.newDatabase("spell_owned_damages");
        MigrationTestSupport.flyway(db).target("20").load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        // A pre-existing, well-formed row owned by an Action -- proves the
        // V21 DEFAULTs backfill value_source/cast_quantity for it.
        Long torchId = jdbc.queryForObject(
                "SELECT id FROM catalog_items WHERE name = 'Torch' AND campaign_id IS NULL", Long.class);
        Long actionId = jdbc.queryForObject(
                "INSERT INTO actions (attack, description, name, catalog_item_id) VALUES (false, 'Light', 'Light', ?) RETURNING id",
                Long.class, torchId);
        Long wellFormedDamageId = jdbc.queryForObject(
                "INSERT INTO damages (amount, damage_type, die, action_id) VALUES (1, 'FIRE', 'D6', ?) RETURNING id",
                Long.class, actionId);

        // A pre-existing orphan row: action_id NULL, and spell_id doesn't
        // exist yet at V20 -- exactly the shape damages_single_owner will
        // reject for new rows once V21 lands.
        Long orphanDamageId = jdbc.queryForObject(
                "INSERT INTO damages (amount, damage_type, die, action_id) VALUES (2, 'COLD', 'D4', NULL) RETURNING id",
                Long.class);

        MigrationTestSupport.flyway(db).load().migrate();

        assertThat(jdbc.queryForObject("SELECT value_source FROM damages WHERE id = ?", String.class, wellFormedDamageId))
                .isEqualTo("FLAT");
        assertThat(jdbc.queryForObject("SELECT cast_quantity FROM damages WHERE id = ?", Integer.class, wellFormedDamageId))
                .isEqualTo(1);

        // The whole point of NOT VALID: the ALTER succeeded even though this
        // row violates the constraint, and the row itself is untouched.
        assertThat(jdbc.queryForObject("SELECT count(*) FROM damages WHERE id = ?", Integer.class, orphanDamageId))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT action_id FROM damages WHERE id = ?", Long.class, orphanDamageId))
                .isNull();

        Long spellId = jdbc.queryForObject("""
                INSERT INTO spells (casting_time_amount, concentration, duration, material_component,
                    ritual, somatic_component, verbal_component, level)
                VALUES (1, false, 0, false, false, false, false, 3) RETURNING id
                """, Long.class);

        // New rows ARE checked: both owners set...
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO damages (amount, damage_type, die, action_id, spell_id) VALUES (1, 'FIRE', 'D6', ?, ?)",
                actionId, spellId))
                .isInstanceOf(DataIntegrityViolationException.class);
        // ...or neither.
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO damages (amount, damage_type, die) VALUES (1, 'FIRE', 'D6')"))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Exactly one owner -- the spell this time -- is fine.
        jdbc.update("INSERT INTO damages (amount, damage_type, die, spell_id) VALUES (1, 'FIRE', 'D6', ?)", spellId);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM damages WHERE spell_id = ?", Integer.class, spellId))
                .isEqualTo(1);
    }
}
