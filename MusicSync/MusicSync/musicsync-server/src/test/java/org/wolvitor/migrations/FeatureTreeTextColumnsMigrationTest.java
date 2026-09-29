package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

// V35 (species seeding, owner ruling S1): SRD trait and feature text runs
// well past 255 characters (Dragonborn's Breath Weapon is ~600), and class
// features and subclasses are longer still. The feature tree's free-text
// columns were varchar(255) since V1; they become text. Runs inside
// @DataJpaTest's per-test transaction, so every insert rolls back.
class FeatureTreeTextColumnsMigrationTest extends PostgresMigrationTestBase {

    private static final String LONG_TEXT = "x".repeat(4000);

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void featureActionAndPassiveTextColumnsAcceptLongText() {
        long classId = jdbc.queryForObject(
                "INSERT INTO classes (campaign_id, name) VALUES (1, 'Text Column Class') RETURNING id", Long.class);
        long featureId = jdbc.queryForObject(
                "INSERT INTO features (class_id, level, description, name) VALUES (?, 1, ?, 'Long Feature') RETURNING id",
                Long.class, classId, LONG_TEXT);
        long actionId = jdbc.queryForObject(
                "INSERT INTO actions (feature_id, action_type, attack, description, name) "
                        + "VALUES (?, 'ACTION', false, ?, 'Long Action') RETURNING id",
                Long.class, featureId, LONG_TEXT);
        long passiveId = jdbc.queryForObject(
                "INSERT INTO passives (feature_id, name, description) VALUES (?, ?, ?) RETURNING id",
                Long.class, featureId, LONG_TEXT, LONG_TEXT);

        assertThat(jdbc.queryForObject("SELECT length(description) FROM features WHERE id = ?", Integer.class, featureId))
                .isEqualTo(4000);
        assertThat(jdbc.queryForObject("SELECT length(description) FROM actions WHERE id = ?", Integer.class, actionId))
                .isEqualTo(4000);
        assertThat(jdbc.queryForObject("SELECT length(name) + length(description) FROM passives WHERE id = ?",
                Integer.class, passiveId)).isEqualTo(8000);
    }

    @Test
    void theColumnsAreTextInTheSchema() {
        for (String[] column : new String[][]{
                {"features", "description"}, {"actions", "description"},
                {"passives", "name"}, {"passives", "description"}}) {
            assertThat(jdbc.queryForObject(
                    "SELECT data_type FROM information_schema.columns WHERE table_name = ? AND column_name = ?",
                    String.class, column[0], column[1]))
                    .as("%s.%s", column[0], column[1])
                    .isEqualTo("text");
        }
    }
}
