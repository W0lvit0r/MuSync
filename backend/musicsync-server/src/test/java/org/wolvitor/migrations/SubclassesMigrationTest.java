package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// V29: feature kinds, subclasses, pick counts and the class-entry subclass link.
@Testcontainers(disabledWithoutDocker = true)
class SubclassesMigrationTest {

    @Test
    void existingFeaturesBecomeGrantedAndTheNewConstraintsHold() {
        DataSource db = PostgresTestContainer.newDatabase("subclasses_v29");
        MigrationTestSupport.flyway(db).target("28").load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        long classId = jdbc.queryForObject(
                "INSERT INTO classes (campaign_id, name) VALUES (1, 'Fighter X') RETURNING id", Long.class);
        long oldFeature = jdbc.queryForObject(
                "INSERT INTO features (class_id, level, description, name) VALUES (?, 1, 'Second Wind', 'Second Wind') RETURNING id",
                Long.class, classId);

        // Pinned to V29: from V31 on, a CHOICE also needs selection_type, which
        // this V29 test's raw INSERTs don't set (FeatsMigrationTest covers V31).
        MigrationTestSupport.flyway(db).target("29").load().migrate();

        assertThat(jdbc.queryForObject("SELECT kind FROM features WHERE id = ?", String.class, oldFeature))
                .isEqualTo("GRANTED");

        long subclassId = jdbc.queryForObject(
                "INSERT INTO subclasses (class_id, campaign_id, name) VALUES (?, 1, 'Champion X') RETURNING id",
                Long.class, classId);
        long choice = jdbc.queryForObject(
                "INSERT INTO features (class_id, level, description, name, kind) VALUES (?, 1, 'd', 'Fighting Style', 'CHOICE') RETURNING id",
                Long.class, classId);
        jdbc.update("INSERT INTO features (parent_feature_id, level, description, name, kind) VALUES (?, 1, 'd', 'Archery', 'OPTION')", choice);
        jdbc.update("INSERT INTO feature_pick_counts (feature_id, level, picks) VALUES (?, 1, 1)", choice);
        jdbc.update("INSERT INTO features (class_id, level, description, name, kind) VALUES (?, 3, 'd', 'Martial Archetype', 'SUBCLASS_SELECTION')", classId);
        jdbc.update("INSERT INTO features (subclass_id, level, description, name) VALUES (?, 3, 'd', 'Improved Critical')", subclassId);

        // two owners
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO features (class_id, subclass_id, level, description, name) VALUES (?, ?, 1, 'd', 'x')", classId, subclassId))
                .isInstanceOf(DataIntegrityViolationException.class);
        // OPTION without a parent
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO features (class_id, level, description, name, kind) VALUES (?, 1, 'd', 'x', 'OPTION')", classId))
                .isInstanceOf(DataIntegrityViolationException.class);
        // non-OPTION with a parent
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO features (parent_feature_id, level, description, name, kind) VALUES (?, 1, 'd', 'x', 'GRANTED')", choice))
                .isInstanceOf(DataIntegrityViolationException.class);
        // a second SUBCLASS_SELECTION on one class
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO features (class_id, level, description, name, kind) VALUES (?, 3, 'd', 'x', 'SUBCLASS_SELECTION')", classId))
                .isInstanceOf(DataIntegrityViolationException.class);
        // SUBCLASS_SELECTION on a subclass
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO features (subclass_id, level, description, name, kind) VALUES (?, 3, 'd', 'x', 'SUBCLASS_SELECTION')", subclassId))
                .isInstanceOf(DataIntegrityViolationException.class);
        // unknown kind
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO features (class_id, level, description, name, kind) VALUES (?, 1, 'd', 'x', 'BOGUS')", classId))
                .isInstanceOf(DataIntegrityViolationException.class);
        // duplicate homebrew subclass name on the same class, case/trim-insensitive
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO subclasses (class_id, campaign_id, name) VALUES (?, 1, '  champion x ')", classId))
                .isInstanceOf(DataIntegrityViolationException.class);
        // duplicate pick-count level
        assertThatThrownBy(() -> jdbc.update("INSERT INTO feature_pick_counts (feature_id, level, picks) VALUES (?, 1, 2)", choice))
                .isInstanceOf(DataIntegrityViolationException.class);

        // character_classes gains the subclass link; a used subclass can't be deleted.
        // character_id is nullable in the baseline, so no characters row is needed
        // (characters has many NOT NULL columns that are irrelevant here).
        jdbc.update("INSERT INTO character_classes (name, class_id, level, subclass_name, subclass_id) VALUES ('Fighter', ?, 3, 'Champion X', ?)",
                classId, subclassId);
        assertThatThrownBy(() -> jdbc.update("DELETE FROM subclasses WHERE id = ?", subclassId))
                .isInstanceOf(DataIntegrityViolationException.class);

        // The new FK columns are indexed.
        assertThat(jdbc.queryForList(
                "SELECT indexname FROM pg_indexes WHERE schemaname = current_schema() AND indexname IN "
                        + "('features_parent_feature_id_idx', 'features_subclass_id_idx', "
                        + "'character_classes_subclass_id_idx', 'subclasses_campaign_id_idx')", String.class))
                .containsExactlyInAnyOrder("features_parent_feature_id_idx", "features_subclass_id_idx",
                        "character_classes_subclass_id_idx", "subclasses_campaign_id_idx");
    }
}
