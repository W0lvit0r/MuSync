package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;

// V20: HEALING joins DamageTypes, so the damage_type CHECK constraint is
// dropped and recreated to include it on all three tables that carry one --
// damages, base_weapons and item_weapon_damages. This exists solely to
// widen those constraints, so the only thing worth proving is that each one
// actually accepts HEALING afterwards.
@Testcontainers(disabledWithoutDocker = true)
class HealingDamageTypeMigrationTest {

    @Test
    void healingIsAcceptedByEveryRecreatedDamageTypeConstraint() {
        DataSource db = PostgresTestContainer.newDatabase("healing_damage_type");
        MigrationTestSupport.flyway(db).load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        // damages: needs a valid single owner per V21's damages_single_owner
        // -- an Action on the globally seeded Torch item.
        Long torchId = jdbc.queryForObject(
                "SELECT id FROM catalog_items WHERE name = 'Torch' AND campaign_id IS NULL", Long.class);
        Long actionId = jdbc.queryForObject(
                "INSERT INTO actions (attack, description, name, catalog_item_id) VALUES (false, 'Light', 'Light', ?) RETURNING id",
                Long.class, torchId);
        Long healingDamageId = jdbc.queryForObject(
                "INSERT INTO damages (amount, damage_type, die, action_id) VALUES (2, 'HEALING', 'D8', ?) RETURNING id",
                Long.class, actionId);
        assertThat(jdbc.queryForObject("SELECT damage_type FROM damages WHERE id = ?", String.class, healingDamageId))
                .isEqualTo("HEALING");

        // base_weapons: weapon_type is UNIQUE and every SRD type is already
        // seeded (V6), so there is no free type left to INSERT a fresh row
        // with -- UPDATE an existing seeded weapon's damage_type instead.
        jdbc.update("UPDATE base_weapons SET damage_type = 'HEALING' WHERE weapon_type = 'DAGGER'");
        assertThat(jdbc.queryForObject("SELECT damage_type FROM base_weapons WHERE weapon_type = 'DAGGER'", String.class))
                .isEqualTo("HEALING");

        // item_weapon_damages: a second row alongside the Dagger's seeded
        // one (V8), same catalog item, a free position.
        Long daggerItemId = jdbc.queryForObject(
                "SELECT s.catalog_item_id FROM item_weapon_stats s JOIN catalog_items c ON c.id = s.catalog_item_id "
                        + "WHERE c.name = 'Dagger' AND c.campaign_id IS NULL", Long.class);
        jdbc.update("INSERT INTO item_weapon_damages (catalog_item_id, position, die, amount, damage_type) "
                + "VALUES (?, 1, 'D4', 1, 'HEALING')", daggerItemId);
        assertThat(jdbc.queryForObject(
                "SELECT damage_type FROM item_weapon_damages WHERE catalog_item_id = ? AND position = 1",
                String.class, daggerItemId))
                .isEqualTo("HEALING");
    }
}
