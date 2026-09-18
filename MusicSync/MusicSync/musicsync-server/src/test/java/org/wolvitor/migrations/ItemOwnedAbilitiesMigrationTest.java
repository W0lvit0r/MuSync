package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// V10 (MUSYNC-220): owner and attunement safety nets on actions/passives.
@Testcontainers(disabledWithoutDocker = true)
class ItemOwnedAbilitiesMigrationTest {

    @Test
    void actionsAndPassivesNeedExactlyOneOwnerAndOnlyItemsMayRequireAttunement() {
        DataSource db = PostgresTestContainer.newDatabase("item_abilities");
        MigrationTestSupport.flyway(db).load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);
        Long itemId = jdbc.queryForObject("SELECT id FROM catalog_items WHERE name = 'Torch' AND campaign_id IS NULL", Long.class);
        Long classId = jdbc.queryForObject("INSERT INTO classes (campaign_id, name) VALUES (1, 'Barbarian') RETURNING id", Long.class);
        Long featureId = jdbc.queryForObject(
                "INSERT INTO features (class_id, level, description, name) VALUES (?, 1, 'Rage', 'Rage') RETURNING id", Long.class, classId);

        jdbc.update("INSERT INTO actions (attack, description, name, catalog_item_id, requires_attunement) VALUES (false, 'Light', 'Light', ?, true)", itemId);
        jdbc.update("INSERT INTO actions (attack, description, name, feature_id) VALUES (false, 'Rage', 'Rage', ?)", featureId);
        jdbc.update("INSERT INTO passives (name, catalog_item_id, requires_attunement) VALUES ('Glow', ?, true)", itemId);

        assertThatThrownBy(() -> jdbc.update("INSERT INTO actions (attack, description, name) VALUES (false, 'Orphan', 'Orphan')"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO actions (attack, description, name, feature_id, catalog_item_id) VALUES (false, 'Both', 'Both', ?, ?)", featureId, itemId))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO actions (attack, description, name, feature_id, requires_attunement) VALUES (false, 'Attuned feature', 'Attuned feature', ?, true)", featureId))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("INSERT INTO passives (name) VALUES ('Orphan')"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO passives (name, feature_id, requires_attunement) VALUES ('Attuned feature', ?, true)", featureId))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM actions", Long.class)).isEqualTo(2);
    }
}
