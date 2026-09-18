package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;

// V15 (BE-2): weapon mastery, seeded per weapon type on the base weapons.
// V16: one-time backfill of item_weapon_stats.mastery from the base weapon.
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

        // V16 backfills every item_weapon_stats row from its base weapon, so
        // only the Net's seeded item is left without a mastery.
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM item_weapon_stats WHERE mastery IS NULL", Integer.class))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT s.mastery FROM item_weapon_stats s "
                        + "JOIN base_weapons b ON b.id = s.base_weapon_id "
                        + "WHERE b.weapon_type = 'NET'", String.class))
                .isNull();

        // Every item_weapon_stats row still matches its base weapon's
        // mastery -- a genuine all-rows check, not a sample.
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM item_weapon_stats s "
                        + "JOIN base_weapons b ON b.id = s.base_weapon_id "
                        + "WHERE s.mastery IS DISTINCT FROM b.mastery", Integer.class))
                .isEqualTo(0);
    }

    private static String masteryOf(JdbcTemplate jdbc, String weaponType) {
        return jdbc.queryForObject(
                "SELECT mastery FROM base_weapons WHERE weapon_type = ?", String.class, weaponType);
    }
}
