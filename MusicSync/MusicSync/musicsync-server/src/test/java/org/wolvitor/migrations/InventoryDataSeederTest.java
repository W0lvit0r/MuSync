package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.Inventory.entities.InventoryItem;
import org.wolvitor.Inventory.repos.InventoryItemRepository;
import org.wolvitor.Inventory.seed.InventoryDataSeeder;
import org.wolvitor.PotionCraft.repos.PlayerIngredientHoldingRepository;
import org.wolvitor.PotionCraft.repos.RecipeRepository;
import org.wolvitor.PotionCraft.seed.PotionCraftDataSeeder;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.common.repos.UserRepository;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// Runs the seed-profile seeder against the Flyway-migrated schema, where the
// SRD items already exist as global catalog items (V8/V9).
class InventoryDataSeederTest extends PostgresMigrationTestBase {

    @Autowired
    private CatalogItemRepository catalogItemRepository;
    @Autowired
    private InventoryItemRepository inventoryItemRepository;
    @Autowired
    private CampaignRepository campaignRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private RecipeRepository recipeRepository;
    @Autowired
    private PlayerIngredientHoldingRepository playerIngredientHoldingRepository;
    @Autowired
    private CharacterRepository characterRepository;

    private InventoryDataSeeder seeder() {
        return new InventoryDataSeeder(catalogItemRepository, inventoryItemRepository, campaignRepository, userRepository, characterRepository);
    }

    private long countNamed(String name) {
        return catalogItemRepository.findAll().stream().filter(item -> item.getName().equals(name)).count();
    }

    @Test
    void reusesTheGlobalSrdItemsInsteadOfCreatingCopies() {
        seeder().run();

        for (String name : List.of("Longsword", "Leather", "Backpack", "Rations (1 day)", "Torch", "Bedroll")) {
            assertThat(countNamed(name)).as(name).isEqualTo(1);
        }
        assertThat(countNamed("Leather Armor")).isZero();
        assertThat(countNamed("Traveler's Pack")).isZero();
        assertThat(countNamed("Trail Rations")).isZero();

        List<String> held = inventoryItemRepository.findAll().stream()
                .map(InventoryItem::getCatalogItem)
                .map(CatalogItem::getName)
                .toList();
        assertThat(held).containsExactlyInAnyOrder("Longsword", "Sunpetal Herb", "Rations (1 day)", "Ring of Protection");
    }

    @Test
    void createsTheDemoMagicItemsWithTypesAndAnAttunableRing() {
        seeder().run();

        CatalogItem ring = catalogItemRepository.findFirstByNameAndCampaignIdIsNullOrderByIdAsc("Ring of Protection").orElseThrow();
        assertThat(ring.isAttunable()).isTrue();
        assertThat(ring.getItemType()).isEqualTo(ItemType.MAGIC_ITEMS);
        assertThat(ring.getRarity()).isEqualTo(Rarity.RARE);

        CatalogItem scroll = catalogItemRepository.findFirstByNameAndCampaignIdIsNullOrderByIdAsc("Scroll of Fireball").orElseThrow();
        assertThat(scroll.getItemType()).isEqualTo(ItemType.SPELLSCROLLS);
    }

    @Test
    void reusesIngredientsAnotherSeederAlreadyCreated() {
        catalogItemRepository.save(new CatalogItem(null, "Sunpetal Herb", "A common healing herb.",
                ItemType.INGREDIENTS, Rarity.COMMON, 0.1));

        seeder().run();

        assertThat(countNamed("Sunpetal Herb")).isEqualTo(1);
    }

    @Test
    void bothSeedersShareIngredientsWhenTheInventorySeederRunsFirst() {
        seeder().run();

        PotionCraftDataSeeder potionCraftSeeder = new PotionCraftDataSeeder(
                catalogItemRepository, recipeRepository, campaignRepository, userRepository, playerIngredientHoldingRepository);
        potionCraftSeeder.run();

        assertThat(countNamed("Sunpetal Herb")).isEqualTo(1);
        assertThat(countNamed("Iron Vial")).isEqualTo(1);
        assertThat(countNamed("Sulfur Dust")).isEqualTo(1);
    }

    @Test
    void theStarterItemsBelongToTheSeedCharacterAndTheRingIsAttuned() {
        seeder().run();

        Long heroId = characterRepository.findAll().stream()
                .filter(character -> "Seed Hero".equals(character.getName()))
                .findFirst().orElseThrow().getId();
        List<InventoryItem> entries = inventoryItemRepository.findAll();
        assertThat(entries).allSatisfy(entry -> assertThat(entry.getCharacterId()).isEqualTo(heroId));
        assertThat(entries).filteredOn(InventoryItem::isAttuned)
                .singleElement()
                .satisfies(entry -> {
                    assertThat(entry.getCatalogItem().getName()).isEqualTo("Ring of Protection");
                    assertThat(entry.isStackable()).isFalse();
                });
    }
}
