package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// V2 (MUSYNC-188): existing catalog items become GENERAL_ITEMs whose old
// category moves to item_type; free-text rarities become enum names.
@Testcontainers(disabledWithoutDocker = true)
class ItemCategorySplitMigrationTest {

    @Test
    void existingItemsAreConvertedToGeneralItemsWithEnumRarities() {
        DataSource db = PostgresTestContainer.newDatabase("category_split");
        MigrationTestSupport.flyway(db).target("1").load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);
        insertItem(jdbc, "Legacy Herb", "INGREDIENTS", "Common");
        insertItem(jdbc, "Legacy Wand", "MAGIC_ITEMS", "Very Rare");
        insertItem(jdbc, "Legacy Rope", "GEAR", null);
        insertItem(jdbc, "Legacy Idol", "MISC", " legendary ");
        insertItem(jdbc, "Legacy Scroll", "SPELLSCROLLS", "Mythic");

        MigrationTestSupport.flyway(db).load().migrate();

        assertItem(jdbc, "Legacy Herb", "INGREDIENTS", "COMMON");
        assertItem(jdbc, "Legacy Wand", "MAGIC_ITEMS", "VERY_RARE");
        assertItem(jdbc, "Legacy Rope", "GEAR", "UNKNOWN");
        assertItem(jdbc, "Legacy Idol", "MISC", "LEGENDARY");
        assertItem(jdbc, "Legacy Scroll", "SPELLSCROLLS", "UNKNOWN");
    }

    @Test
    void oldCategoryValuesAndFreeTextRaritiesAreRejectedAfterwards() {
        DataSource db = PostgresTestContainer.newDatabase("category_split_checks");
        MigrationTestSupport.flyway(db).load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        assertThatThrownBy(() -> insertItem(jdbc, "Old", "GEAR", "COMMON"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO catalog_items (name, category, item_type, rarity) VALUES ('X', 'GENERAL_ITEM', 'GEAR', 'Common')"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private static void insertItem(JdbcTemplate jdbc, String name, String category, String rarity) {
        jdbc.update("INSERT INTO catalog_items (name, category, rarity) VALUES (?, ?, ?)", name, category, rarity);
    }

    private static void assertItem(JdbcTemplate jdbc, String name, String expectedItemType, String expectedRarity) {
        Map<String, Object> row = jdbc.queryForMap(
                "SELECT category, item_type, rarity FROM catalog_items WHERE name = ?", name);
        assertThat(row.get("category")).isEqualTo("GENERAL_ITEM");
        assertThat(row.get("item_type")).isEqualTo(expectedItemType);
        assertThat(row.get("rarity")).isEqualTo(expectedRarity);
    }
}
