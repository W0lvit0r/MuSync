package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// MUSYNC-244: consent_items is added empty and consent_selections gains a
// nullable consent_item_id. The migration itself moves no data - provisioning
// happens at runtime, per campaign, on first access.
@Testcontainers(disabledWithoutDocker = true)
class CampaignConsentItemsMigrationTest {

    @Test
    void existingSelectionsSurviveWithConsentItemIdNull() {
        DataSource db = PostgresTestContainer.newDatabase("consent_items");
        MigrationTestSupport.flyway(db).target("17").load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);
        long topicId = jdbc.queryForObject(
                "INSERT INTO consent_topics (active, name, description, ordering) "
                        + "VALUES (true, 'Blood', 'desc', 1) RETURNING id", Long.class);
        long selectionId = jdbc.queryForObject(
                "INSERT INTO consent_selections (campaign_id, player_user_id, topic_id, color) "
                        + "VALUES (1, 5, ?, 'YELLOW') RETURNING id", Long.class, topicId);

        MigrationTestSupport.flyway(db).load().migrate();

        assertThat(jdbc.queryForObject(
                "SELECT color FROM consent_selections WHERE id = ?", String.class, selectionId))
                .isEqualTo("YELLOW");
        assertThat(jdbc.queryForObject(
                "SELECT consent_item_id FROM consent_selections WHERE id = ?", Long.class, selectionId))
                .isNull();
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM consent_items", Integer.class))
                .isZero();
    }

    @Test
    void twoCampaignsCanCopyTheSameGlobalTopicButOneCampaignCannotCopyItTwice() {
        DataSource db = PostgresTestContainer.newDatabase("consent_items_race");
        MigrationTestSupport.flyway(db).load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);
        long topicId = jdbc.queryForObject(
                "INSERT INTO consent_topics (active, name, description, ordering) "
                        + "VALUES (true, 'Blood', 'desc', 1) RETURNING id", Long.class);

        jdbc.update("INSERT INTO consent_items (campaign_id, name, ordering, source_topic_id) "
                + "VALUES (1, 'Blood', 1, ?)", topicId);
        jdbc.update("INSERT INTO consent_items (campaign_id, name, ordering, source_topic_id) "
                + "VALUES (2, 'Blood', 1, ?)", topicId);

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO consent_items (campaign_id, name, ordering, source_topic_id) "
                        + "VALUES (1, 'Blood copy', 2, ?)", topicId))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void dmAddedItemsHaveNoSourceTopicAndDoNotCollide() {
        DataSource db = PostgresTestContainer.newDatabase("consent_items_custom");
        MigrationTestSupport.flyway(db).load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        jdbc.update("INSERT INTO consent_items (campaign_id, name, ordering) VALUES (1, 'Clowns', 9)");
        jdbc.update("INSERT INTO consent_items (campaign_id, name, ordering) VALUES (1, 'Heights', 10)");

        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM consent_items WHERE campaign_id = 1 AND source_topic_id IS NULL",
                Integer.class))
                .isEqualTo(2);
    }

    @Test
    void deletingAnItemCascadesToItsSelections() {
        DataSource db = PostgresTestContainer.newDatabase("consent_items_cascade");
        MigrationTestSupport.flyway(db).load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);
        long itemId = jdbc.queryForObject(
                "INSERT INTO consent_items (campaign_id, name, ordering) VALUES (1, 'Clowns', 1) RETURNING id",
                Long.class);
        jdbc.update("INSERT INTO consent_selections (campaign_id, player_user_id, consent_item_id, color) "
                + "VALUES (1, 5, ?, 'RED')", itemId);

        jdbc.update("DELETE FROM consent_items WHERE id = ?", itemId);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM consent_selections", Integer.class))
                .isZero();
    }
}
