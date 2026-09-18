package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// V13 (MUSYNC-229): one weapon attack per item, only on item-owned actions.
@Testcontainers(disabledWithoutDocker = true)
class WeaponAttackMigrationTest {

    @Test
    void anItemHasAtMostOneWeaponAttackAndFeaturesHaveNone() {
        DataSource db = PostgresTestContainer.newDatabase("weapon_attacks");
        MigrationTestSupport.flyway(db).load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);
        long longsword = jdbc.queryForObject("SELECT id FROM catalog_items WHERE name = 'Longsword' AND campaign_id IS NULL", Long.class);
        long dagger = jdbc.queryForObject("SELECT id FROM catalog_items WHERE name = 'Dagger' AND campaign_id IS NULL", Long.class);
        long classId = jdbc.queryForObject("INSERT INTO classes (campaign_id, name) VALUES (1, 'Fighter') RETURNING id", Long.class);
        long featureId = jdbc.queryForObject(
                "INSERT INTO features (class_id, level, description, name) VALUES (?, 1, 'Second Wind', 'Second Wind') RETURNING id", Long.class, classId);

        jdbc.update("INSERT INTO actions (attack, description, name, catalog_item_id, weapon_attack, attack_modifier) VALUES (true, 'Longsword', 'Longsword', ?, true, 1)", longsword);
        jdbc.update("INSERT INTO actions (attack, description, name, catalog_item_id, weapon_attack) VALUES (true, 'Dagger', 'Dagger', ?, true)", dagger);
        jdbc.update("INSERT INTO actions (attack, description, name, catalog_item_id) VALUES (false, 'Extra', 'Extra', ?)", longsword);

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO actions (attack, description, name, catalog_item_id, weapon_attack) VALUES (true, 'Second', 'Second', ?, true)", longsword))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO actions (attack, description, name, feature_id, weapon_attack) VALUES (true, 'Feature', 'Feature', ?, true)", featureId))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(jdbc.queryForObject("SELECT attack_modifier FROM actions WHERE description = 'Longsword'", Integer.class))
                .isEqualTo(1);
    }
}
