package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;

// V14: actions and features gain a short name, backfilled from description.
@Testcontainers(disabledWithoutDocker = true)
class ActionFeatureNameMigrationTest {

    @Test
    void namesAreDerivedFromTheExistingDescription() {
        DataSource db = PostgresTestContainer.newDatabase("ability_names");
        MigrationTestSupport.flyway(db).target("13").load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        long classId = jdbc.queryForObject(
                "INSERT INTO classes (campaign_id, name) VALUES (1, 'Fighter') RETURNING id", Long.class);
        long shortFeature = jdbc.queryForObject(
                "INSERT INTO features (class_id, level, description) VALUES (?, 1, 'Rage') RETURNING id",
                Long.class, classId);
        long sentenceFeature = jdbc.queryForObject(
                "INSERT INTO features (class_id, level, description) VALUES (?, 1, 'Second Wind. You regain hit points.') RETURNING id",
                Long.class, classId);
        long longFeature = jdbc.queryForObject(
                "INSERT INTO features (class_id, level, description) VALUES (?, 1, ?) RETURNING id",
                Long.class, classId, "x".repeat(200));
        long emptyFeature = jdbc.queryForObject(
                "INSERT INTO features (class_id, level, description) VALUES (?, 1, '') RETURNING id",
                Long.class, classId);
        long nullDescriptionFeature = jdbc.queryForObject(
                "INSERT INTO features (class_id, level, description) VALUES (?, 1, NULL) RETURNING id",
                Long.class, classId);
        jdbc.update("INSERT INTO actions (attack, description, feature_id) VALUES (false, 'Reckless Attack. You throw aside all defence.', ?)",
                shortFeature);

        MigrationTestSupport.flyway(db).load().migrate();

        assertThat(featureName(jdbc, shortFeature)).isEqualTo("Rage");
        assertThat(featureName(jdbc, sentenceFeature)).isEqualTo("Second Wind");
        assertThat(featureName(jdbc, longFeature)).isEqualTo("x".repeat(60));
        assertThat(featureName(jdbc, emptyFeature)).isEqualTo("Unnamed");
        assertThat(featureName(jdbc, nullDescriptionFeature)).isEqualTo("Unnamed");
        assertThat(jdbc.queryForObject("SELECT name FROM actions WHERE feature_id = ?", String.class, shortFeature))
                .isEqualTo("Reckless Attack");
    }

    private static String featureName(JdbcTemplate jdbc, long id) {
        return jdbc.queryForObject("SELECT name FROM features WHERE id = ?", String.class, id);
    }
}
