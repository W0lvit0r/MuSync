package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.enums.ItemCategory;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

// V9 (MUSYNC-218): SRD adventuring gear, tools and ammunition as global items.
class AdventuringGearSeedTest extends PostgresMigrationTestBase {

    private static final long NO_CAMPAIGN = -1L;

    @Autowired
    private CatalogItemRepository catalogItemRepository;

    private Map<String, CatalogItem> generalItemsByName() {
        List<CatalogItem> items = catalogItemRepository.findVisibleToCampaign(NO_CAMPAIGN, ItemCategory.GENERAL_ITEM, null);
        return items.stream().collect(Collectors.toMap(CatalogItem::getName, Function.identity()));
    }

    @Test
    void seedsEveryGearItemOnceAsACommonGlobalItem() {
        List<CatalogItem> items = catalogItemRepository.findVisibleToCampaign(NO_CAMPAIGN, ItemCategory.GENERAL_ITEM, null);

        assertThat(items).hasSize(137);
        assertThat(items).extracting(CatalogItem::getName).doesNotHaveDuplicates();
        assertThat(items).allSatisfy(item -> {
            assertThat(item.getCampaignId()).isNull();
            assertThat(item.getRarity()).isEqualTo(Rarity.COMMON);
            assertThat(item.isAttunable()).isFalse();
            assertThat(item.getValue()).isNotNull();
            assertThat(item.getWeight()).isNotNull();
        });
        assertThat(items).filteredOn(item -> item.getItemType() == ItemType.MAGIC_ITEMS)
                .extracting(CatalogItem::getName)
                .containsExactly("Potion of Healing");
        assertThat(items).filteredOn(item -> item.getItemType() == ItemType.GEAR).hasSize(136);
    }

    @Test
    void containsTheNamesSeenInDndBeyondExports() {
        assertThat(generalItemsByName()).containsKeys(
                "Backpack", "Bedroll", "Book", "Chest", "Clothes, Common", "Crossbow Bolts", "Holy Symbol",
                "Holy Water (flask)", "Mess Kit", "Rations (1 day)", "Rope, Hempen (50 feet)", "Tinderbox",
                "Torch", "Waterskin", "Alchemist's Supplies", "Thieves' Tools", "Herbalism Kit", "Arrows");
    }

    @Test
    void spotValues() {
        Map<String, CatalogItem> items = generalItemsByName();

        assertThat(items.get("Backpack").getValue()).isEqualByComparingTo("2.00");
        assertThat(items.get("Backpack").getWeight()).isEqualTo(5.0);
        assertThat(items.get("Rope, Hempen (50 feet)").getWeight()).isEqualTo(10.0);
        assertThat(items.get("Torch").getValue()).isEqualByComparingTo("0.01");
        assertThat(items.get("Rations (1 day)").getValue()).isEqualByComparingTo("0.50");
        assertThat(items.get("Spyglass").getValue()).isEqualByComparingTo("1000.00");
        assertThat(items.get("Crossbow Bolts").getValue()).isEqualByComparingTo("0.05");
        assertThat(items.get("Crossbow Bolts").getWeight()).isEqualTo(0.075);
        assertThat(items.get("Piton").getWeight()).isEqualTo(0.25);
        assertThat(items.get("Potion of Healing").getValue()).isEqualByComparingTo("50.00");
        assertThat(items.get("Alchemist's Supplies").getWeight()).isEqualTo(8.0);
    }
}
