package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// V44: a row a background granted stands beside the character's own stack of
// the same item; everything else about stacks stays as V11 made it.
@Testcontainers(disabledWithoutDocker = true)
class V44BackgroundStackIndexTest {

    private JdbcTemplate jdbc;

    private void migrate(String name) {
        DataSource db = PostgresTestContainer.newDatabase(name);
        MigrationTestSupport.flyway(db).load().migrate();
        jdbc = new JdbcTemplate(db);
    }

    private Long character() {
        return jdbc.queryForObject("""
                INSERT INTO characters (campaign_id, owner_id, name, heroic_inspiration, manual_review,
                    saving_throw_strength_proficient, saving_throw_dexterity_proficient,
                    saving_throw_constitution_proficient, saving_throw_intelligence_proficient,
                    saving_throw_wisdom_proficient, saving_throw_charisma_proficient)
                VALUES (1, 5, 'V44', false, false, false, false, false, false, false, false)
                RETURNING id
                """, Long.class);
    }

    private Long item() {
        return jdbc.queryForObject(
                "INSERT INTO catalog_items (name, category, rarity) VALUES ('Pouch', 'GENERAL_ITEM', 'COMMON') RETURNING id",
                Long.class);
    }

    private void characterRow(Long character, Long item, boolean flagged) {
        jdbc.update("INSERT INTO inventory_items (campaign_id, character_id, catalog_item_id, quantity, from_background) "
                + "VALUES (1, ?, ?, 1, ?)", character, item, flagged);
    }

    private void partyRow(Long item) {
        jdbc.update("INSERT INTO inventory_items (campaign_id, user_id, catalog_item_id, quantity) VALUES (1, 0, ?, 1)", item);
    }

    @Test
    void aBoughtRowAndAFlaggedRowOfOneItemAreAllowed() {
        migrate("v44_bought_and_flagged");
        Long character = character();
        Long item = item();

        characterRow(character, item, false);
        characterRow(character, item, true);
        // Two equipment rows may name one item.
        characterRow(character, item, true);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM inventory_items WHERE character_id = ?",
                Integer.class, character)).isEqualTo(3);
    }

    @Test
    void twoUnflaggedStacksAreStillRejected() {
        migrate("v44_two_stacks");
        Long character = character();
        Long item = item();
        characterRow(character, item, false);

        assertThatThrownBy(() -> characterRow(character, item, false))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("inventory_items_character_stack_key");
    }

    @Test
    void thePartyIndexIsUntouched() {
        migrate("v44_party");
        Long item = item();
        partyRow(item);

        assertThatThrownBy(() -> partyRow(item))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("inventory_items_owner_stack_key");
        assertThat(jdbc.queryForObject("SELECT indexdef FROM pg_indexes WHERE indexname = 'inventory_items_owner_stack_key'",
                String.class)).contains("(campaign_id, user_id, catalog_item_id)")
                .contains("stackable").contains("character_id IS NULL").doesNotContain("from_background");
    }
}
