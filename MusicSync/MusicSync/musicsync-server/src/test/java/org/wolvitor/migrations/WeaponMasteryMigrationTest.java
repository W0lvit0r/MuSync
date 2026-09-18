package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;

// V15 (BE-2): weapon mastery, seeded per weapon type on the base weapons.
@Testcontainers(disabledWithoutDocker = true)
class WeaponMasteryMigrationTest {

    @Test
    void everyBaseWeaponButTheNetGetsItsMastery() {
        DataSource db = PostgresTestContainer.newDatabase("weapon_mastery");
        MigrationTestSupport.flyway(db).target("14").load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        MigrationTestSupport.flyway(db).load().migrate();

        assertThat(masteryOf(jdbc, "DAGGER")).isEqualTo("NICK");
        assertThat(masteryOf(jdbc, "LONGSWORD")).isEqualTo("SAP");
        assertThat(masteryOf(jdbc, "GREATAXE")).isEqualTo("CLEAVE");
        assertThat(masteryOf(jdbc, "GREATSWORD")).isEqualTo("GRAZE");
        assertThat(masteryOf(jdbc, "CROSSBOW_HEAVY")).isEqualTo("PUSH");
        assertThat(masteryOf(jdbc, "QUARTERSTAFF")).isEqualTo("TOPPLE");
        assertThat(masteryOf(jdbc, "SHORTBOW")).isEqualTo("VEX");
        assertThat(masteryOf(jdbc, "WHIP")).isEqualTo("SLOW");
        assertThat(masteryOf(jdbc, "NET")).isNull();

        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM base_weapons WHERE mastery IS NULL", Integer.class))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM item_weapon_stats WHERE mastery IS NOT NULL", Integer.class))
                .isEqualTo(0);
    }

    private static String masteryOf(JdbcTemplate jdbc, String weaponType) {
        return jdbc.queryForObject(
                "SELECT mastery FROM base_weapons WHERE weapon_type = ?", String.class, weaponType);
    }
}
