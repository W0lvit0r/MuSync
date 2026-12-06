package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// V22: spells gain attack_roll (NOT NULL, backfilled false for every
// pre-existing spell -- roughly 319 SRD spells in every deployed
// environment) and save_ability, restricted to the six standard abilities.
@Testcontainers(disabledWithoutDocker = true)
class SpellAttackAndSaveMechanicsMigrationTest {

    @Test
    void attackRollBackfillsFalseAndSaveAbilityIsRestrictedToTheSixAbilities() {
        DataSource db = PostgresTestContainer.newDatabase("spell_attack_and_save");
        MigrationTestSupport.flyway(db).target("21").load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        // A pre-existing spell row, inserted before attack_roll/save_ability
        // exist.
        Long spellId = jdbc.queryForObject("""
                INSERT INTO spells (casting_time_amount, concentration, duration, material_component,
                    ritual, somatic_component, verbal_component, level)
                VALUES (1, false, 0, false, false, false, false, 3) RETURNING id
                """, Long.class);

        MigrationTestSupport.flyway(db).load().migrate();

        assertThat(jdbc.queryForObject("SELECT attack_roll FROM spells WHERE id = ?", Boolean.class, spellId))
                .isFalse();

        assertThat(jdbc.update("UPDATE spells SET save_ability = 'DEX' WHERE id = ?", spellId)).isEqualTo(1);
        assertThatThrownBy(() -> jdbc.update("UPDATE spells SET save_ability = 'LUCK' WHERE id = ?", spellId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
