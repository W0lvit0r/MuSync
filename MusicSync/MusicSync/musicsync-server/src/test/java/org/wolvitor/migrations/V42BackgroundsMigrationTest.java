package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// V42: backgrounds, their starting-equipment rows, and features owned by a background.
@Testcontainers(disabledWithoutDocker = true)
class V42BackgroundsMigrationTest {

    private JdbcTemplate jdbc;

    private void migrate(String name) {
        DataSource db = PostgresTestContainer.newDatabase(name);
        MigrationTestSupport.flyway(db).load().migrate();
        jdbc = new JdbcTemplate(db);
    }

    private Long background(Long campaignId, String name) {
        return jdbc.queryForObject(
                "INSERT INTO backgrounds (campaign_id, name) VALUES (?, ?) RETURNING id", Long.class, campaignId, name);
    }

    private Long item(String name) {
        return jdbc.queryForObject(
                "INSERT INTO catalog_items (name, category, rarity) VALUES (?, 'GENERAL_ITEM', 'COMMON') RETURNING id",
                Long.class, name);
    }

    @Test
    void tablesExistAndGoldDefaultsToZero() {
        migrate("v42_tables");
        Long id = background(1L, "Acolyte");

        assertThat(jdbc.queryForObject("SELECT gold FROM backgrounds WHERE id = ?", Integer.class, id)).isZero();
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM information_schema.tables WHERE table_name IN "
                        + "('backgrounds', 'background_equipment', 'background_equipment_items')", Integer.class))
                .isEqualTo(3);
    }

    @Test
    void goldCannotBeNegativeAndQuantityCannotBeZero() {
        migrate("v42_checks");
        Long id = background(1L, "Acolyte");

        assertThatThrownBy(() -> jdbc.update("UPDATE backgrounds SET gold = -1 WHERE id = ?", id))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO background_equipment (background_id, position, quantity) VALUES (?, 0, 0)", id))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void sourceKeyIsGlobalOnly() {
        migrate("v42_source_key");

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO backgrounds (campaign_id, name, source_key) VALUES (1, 'X', 'srd.x')"))
                .isInstanceOf(DataIntegrityViolationException.class);
        jdbc.update("INSERT INTO backgrounds (name, source_key) VALUES ('Y', 'srd.y')");
    }

    @Test
    void aFeatureHasASingleOwner() {
        migrate("v42_single_owner");
        Long bg = background(1L, "Acolyte");
        Long feat = jdbc.queryForObject(
                "INSERT INTO feats (campaign_id, name) VALUES (1, 'F') RETURNING id", Long.class);

        jdbc.update("INSERT INTO features (name, level, kind, background_id) VALUES ('Shelter', 1, 'GRANTED', ?)", bg);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO features (name, level, kind, feat_id, background_id) VALUES ('Both', 1, 'GRANTED', ?, ?)",
                feat, bg)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deletingABackgroundCascadesAndAnItemInARowCannotBeDeleted() {
        migrate("v42_cascade");
        Long bg = background(1L, "Acolyte");
        Long item = item("Vestments");
        jdbc.update("INSERT INTO features (name, level, kind, background_id) VALUES ('Shelter', 1, 'GRANTED', ?)", bg);
        Long row = jdbc.queryForObject(
                "INSERT INTO background_equipment (background_id, position, quantity) VALUES (?, 0, 1) RETURNING id",
                Long.class, bg);
        jdbc.update("INSERT INTO background_equipment_items (equipment_id, catalog_item_id, position) VALUES (?, ?, 0)",
                row, item);

        assertThatThrownBy(() -> jdbc.update("DELETE FROM catalog_items WHERE id = ?", item))
                .isInstanceOf(DataIntegrityViolationException.class);

        jdbc.update("DELETE FROM backgrounds WHERE id = ?", bg);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM features WHERE background_id = ?", Integer.class, bg)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM background_equipment", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM background_equipment_items", Integer.class)).isZero();
        jdbc.update("DELETE FROM catalog_items WHERE id = ?", item);
    }
}
