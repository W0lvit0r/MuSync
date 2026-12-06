package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

// V12 (MUSYNC-225): existing user-based inventory rows move to the user's
// oldest character in that campaign.
@Testcontainers(disabledWithoutDocker = true)
class InventoryToCharacterMigrationTest {

    private static final String NOTE =
            "Inventory was migrated from the user to this character — check whether items belong to another character.";

    @Test
    void rowsMoveToTheOldestCharacterAndAmbiguousOwnersAreFlagged() {
        DataSource db = PostgresTestContainer.newDatabase("inventory_to_character");
        MigrationTestSupport.flyway(db).target("11").load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);
        long torch = jdbc.queryForObject("SELECT id FROM catalog_items WHERE name = 'Torch' AND campaign_id IS NULL", Long.class);
        long rope = jdbc.queryForObject("SELECT id FROM catalog_items WHERE name = 'Rope, Hempen (50 feet)' AND campaign_id IS NULL", Long.class);

        long single = CharacterInventoryMigrationTest.insertCharacter(jdbc, 1, 10, "Single");
        long oldest = CharacterInventoryMigrationTest.insertCharacter(jdbc, 1, 11, "Oldest");
        long younger = CharacterInventoryMigrationTest.insertCharacter(jdbc, 1, 11, "Younger");
        jdbc.update("UPDATE characters SET manual_review = true, manual_review_reason = 'Old reason' WHERE id = ?", oldest);
        long otherCampaign = CharacterInventoryMigrationTest.insertCharacter(jdbc, 2, 13, "Elsewhere");
        long unusedFirst = CharacterInventoryMigrationTest.insertCharacter(jdbc, 1, 14, "No items 1");
        CharacterInventoryMigrationTest.insertCharacter(jdbc, 1, 14, "No items 2");

        insertLegacyRow(jdbc, 10, torch, 2);
        insertLegacyRow(jdbc, 11, torch, 3);
        insertLegacyRow(jdbc, 11, rope, 1);
        insertLegacyRow(jdbc, 12, torch, 4);
        insertLegacyRow(jdbc, 13, torch, 5);
        insertLegacyRow(jdbc, 0, torch, 6);

        MigrationTestSupport.flyway(db).load().migrate();

        assertThat(characterOfRow(jdbc, 10, torch)).isEqualTo(single);
        assertThat(characterOfRow(jdbc, 11, torch)).isEqualTo(oldest);
        assertThat(characterOfRow(jdbc, 11, rope)).isEqualTo(oldest);
        assertThat(characterOfRow(jdbc, 12, torch)).isNull();
        assertThat(characterOfRow(jdbc, 13, torch)).isNull();
        assertThat(characterOfRow(jdbc, 0, torch)).isNull();

        assertReview(jdbc, single, false, null);
        assertReview(jdbc, oldest, true, "Old reason; " + NOTE);
        assertReview(jdbc, younger, false, null);
        assertReview(jdbc, otherCampaign, false, null);
        assertReview(jdbc, unusedFirst, false, null);
    }

    @Test
    void theNoteIsTheWholeReasonWhenThereWasNone() {
        DataSource db = PostgresTestContainer.newDatabase("inventory_to_character_note");
        MigrationTestSupport.flyway(db).target("11").load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);
        long torch = jdbc.queryForObject("SELECT id FROM catalog_items WHERE name = 'Torch' AND campaign_id IS NULL", Long.class);
        long oldest = CharacterInventoryMigrationTest.insertCharacter(jdbc, 1, 11, "Oldest");
        CharacterInventoryMigrationTest.insertCharacter(jdbc, 1, 11, "Younger");
        jdbc.update("UPDATE characters SET manual_review_reason = '' WHERE id = ?", oldest);
        insertLegacyRow(jdbc, 11, torch, 1);

        MigrationTestSupport.flyway(db).load().migrate();

        assertReview(jdbc, oldest, true, NOTE);
    }

    private static void insertLegacyRow(JdbcTemplate jdbc, long userId, long itemId, int quantity) {
        jdbc.update("INSERT INTO inventory_items (campaign_id, user_id, catalog_item_id, quantity) VALUES (1, ?, ?, ?)",
                userId, itemId, quantity);
    }

    private static Long characterOfRow(JdbcTemplate jdbc, long userId, long itemId) {
        return jdbc.queryForObject(
                "SELECT character_id FROM inventory_items WHERE user_id = ? AND catalog_item_id = ?",
                Long.class, userId, itemId);
    }

    private static void assertReview(JdbcTemplate jdbc, long characterId, boolean flagged, String reason) {
        Map<String, Object> row = jdbc.queryForMap(
                "SELECT manual_review, manual_review_reason FROM characters WHERE id = ?", characterId);
        assertThat(row.get("manual_review")).isEqualTo(flagged);
        assertThat(row.get("manual_review_reason")).isEqualTo(reason);
    }
}
