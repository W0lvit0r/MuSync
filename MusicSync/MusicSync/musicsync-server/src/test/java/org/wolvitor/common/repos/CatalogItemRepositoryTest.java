package org.wolvitor.common.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.enums.ItemCategory;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class CatalogItemRepositoryTest {

    @Autowired
    private CatalogItemRepository catalogItemRepository;

    @Test
    void savesAndFindsCatalogItemWithAllFields() {
        CatalogItem item = new CatalogItem(
                null,
                "Iron Sword",
                "A basic iron sword.",
                ItemCategory.GEAR,
                "Common",
                3.0
        );

        CatalogItem saved = catalogItemRepository.save(item);
        Optional<CatalogItem> found = catalogItemRepository.findById(saved.getId());

        assertThat(found).isPresent();
        assertThat(found.get().getName()).isEqualTo("Iron Sword");
        assertThat(found.get().getDescription()).isEqualTo("A basic iron sword.");
        assertThat(found.get().getCategory()).isEqualTo(ItemCategory.GEAR);
        assertThat(found.get().getRarity()).isEqualTo("Common");
        assertThat(found.get().getWeight()).isEqualTo(3.0);
    }

    @Test
    void savesAndFindsCatalogItemWithOptionalFieldsNull() {
        CatalogItem item = new CatalogItem(
                null,
                "Mystery Ingredient",
                null,
                ItemCategory.INGREDIENTS,
                null,
                null
        );

        CatalogItem saved = catalogItemRepository.save(item);
        Optional<CatalogItem> found = catalogItemRepository.findById(saved.getId());

        assertThat(found).isPresent();
        assertThat(found.get().getDescription()).isNull();
        assertThat(found.get().getRarity()).isNull();
        assertThat(found.get().getWeight()).isNull();
    }

    @Test
    void findVisibleToCampaignReturnsGlobalAndCampaignScopedItemsOnly() {
        catalogItemRepository.save(
                new CatalogItem(null, "Global Torch", null, ItemCategory.MISC, "Common", 1.0));

        CatalogItem campaignOneItem = new CatalogItem(null, "Homebrew Blade", null, ItemCategory.GEAR, "Rare", 4.0);
        campaignOneItem.setCampaignId(1L);
        catalogItemRepository.save(campaignOneItem);

        CatalogItem campaignTwoItem = new CatalogItem(null, "Other Campaign's Item", null, ItemCategory.GEAR, "Rare", 4.0);
        campaignTwoItem.setCampaignId(2L);
        catalogItemRepository.save(campaignTwoItem);

        List<CatalogItem> result = catalogItemRepository.findVisibleToCampaign(1L, null);

        assertThat(result).extracting(CatalogItem::getName)
                .containsExactlyInAnyOrder("Global Torch", "Homebrew Blade");
    }

    @Test
    void findVisibleToCampaignFiltersByCategoryWhenProvided() {
        CatalogItem gear = new CatalogItem(null, "Homebrew Blade", null, ItemCategory.GEAR, "Rare", 4.0);
        gear.setCampaignId(1L);
        catalogItemRepository.save(gear);

        CatalogItem misc = new CatalogItem(null, "Homebrew Trinket", null, ItemCategory.MISC, "Rare", 0.5);
        misc.setCampaignId(1L);
        catalogItemRepository.save(misc);

        List<CatalogItem> result = catalogItemRepository.findVisibleToCampaign(1L, ItemCategory.GEAR);

        assertThat(result).extracting(CatalogItem::getName).containsExactly("Homebrew Blade");
    }
}
