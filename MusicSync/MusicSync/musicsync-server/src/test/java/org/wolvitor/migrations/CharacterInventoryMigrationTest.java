package org.wolvitor.migrations;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// V11 (MUSYNC-224): stack uniqueness per character / per party, one row per
// copy for non-stackable (attunable) items, attunement only on character rows,
// rows disappear with their character.
@Testcontainers(disabledWithoutDocker = true)
class CharacterInventoryMigrationTest {

    private JdbcTemplate jdbc;
    private long torchId;
    private long ringId;
    private long characterId;

    static long insertCharacter(JdbcTemplate jdbc, long campaignId, long ownerId, String name) {
        return jdbc.queryForObject("""
                INSERT INTO characters (campaign_id, owner_id, name, heroic_inspiration, manual_review,
                    saving_throw_strength_proficient, saving_throw_dexterity_proficient,
                    saving_throw_constitution_proficient, saving_throw_intelligence_proficient,
                    saving_throw_wisdom_proficient, saving_throw_charisma_proficient)
                VALUES (?, ?, ?, false, false, false, false, false, false, false, false)
                RETURNING id
                """, Long.class, campaignId, ownerId, name);
    }

    @BeforeEach
    void setUp() {
        DataSource db = PostgresTestContainer.newDatabase("character_inventory");
        MigrationTestSupport.flyway(db).load().migrate();
        jdbc = new JdbcTemplate(db);
        torchId = jdbc.queryForObject("SELECT id FROM catalog_items WHERE name = 'Torch' AND campaign_id IS NULL", Long.class);
        ringId = jdbc.queryForObject("""
                INSERT INTO catalog_items (name, category, item_type, rarity, attunable, campaign_id)
                VALUES ('Ring of Warning', 'GENERAL_ITEM', 'MAGIC_ITEMS', 'UNCOMMON', true, 1)
                RETURNING id
                """, Long.class);
        characterId = insertCharacter(jdbc, 1, 10, "Ivy");
    }

    private void insertRow(Long characterIdOrNull, long userId, long itemId, int quantity, boolean stackable, boolean attuned) {
        jdbc.update("""
                INSERT INTO inventory_items (campaign_id, user_id, character_id, catalog_item_id, quantity, stackable, attuned)
                VALUES (1, ?, ?, ?, ?, ?, ?)
                """, userId, characterIdOrNull, itemId, quantity, stackable, attuned);
    }

    @Test
    void aCharacterHasOneStackPerStackableItemButManyCopiesOfAnAttunableOne() {
        insertRow(characterId, 10, torchId, 5, true, false);
        insertRow(characterId, 10, ringId, 1, false, true);
        insertRow(characterId, 10, ringId, 1, false, false);

        assertThatThrownBy(() -> insertRow(characterId, 10, torchId, 1, true, false))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM inventory_items", Long.class)).isEqualTo(3);
    }

    @Test
    void twoCharactersOfTheSameUserEachHaveTheirOwnStack() {
        long secondCharacter = insertCharacter(jdbc, 1, 10, "Ivy's twin");

        insertRow(characterId, 10, torchId, 5, true, false);
        insertRow(secondCharacter, 10, torchId, 2, true, false);

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM inventory_items", Long.class)).isEqualTo(2);
    }

    @Test
    void thePartyHasOneStackPerStackableItem() {
        insertRow(null, 0, torchId, 3, true, false);
        insertRow(null, 0, ringId, 1, false, false);
        insertRow(null, 0, ringId, 1, false, false);

        assertThatThrownBy(() -> insertRow(null, 0, torchId, 1, true, false))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void copiesHoldExactlyOneAndOnlyCharacterRowsCanBeAttuned() {
        assertThatThrownBy(() -> insertRow(characterId, 10, ringId, 2, false, false))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertRow(null, 0, ringId, 1, false, true))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deletingACharacterDeletesItsRows() {
        insertRow(characterId, 10, torchId, 5, true, false);
        insertRow(null, 0, torchId, 3, true, false);

        jdbc.update("DELETE FROM characters WHERE id = ?", characterId);

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM inventory_items", Long.class)).isEqualTo(1);
    }
}
