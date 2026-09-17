package org.wolvitor.PotionCraft.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.wolvitor.PotionCraft.entities.PlayerIngredientHolding;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
class PlayerIngredientHoldingRepositoryTest {

    @Autowired
    private PlayerIngredientHoldingRepository playerIngredientHoldingRepository;

    @Autowired
    private CatalogItemRepository catalogItemRepository;

    @Test
    void savesAndFindsHoldingWithCatalogItem() {
        CatalogItem herb = catalogItemRepository.save(
                new CatalogItem(null, "Sunpetal Herb", "A common healing herb.", ItemType.INGREDIENTS, Rarity.COMMON, 0.1));

        PlayerIngredientHolding holding = new PlayerIngredientHolding(null, 1L, 2L, herb, 5);
        PlayerIngredientHolding saved = playerIngredientHoldingRepository.save(holding);
        Optional<PlayerIngredientHolding> found = playerIngredientHoldingRepository.findById(saved.getId());

        assertThat(found).isPresent();
        assertThat(found.get().getCampaignId()).isEqualTo(1L);
        assertThat(found.get().getUserId()).isEqualTo(2L);
        assertThat(found.get().getCatalogItem().getName()).isEqualTo("Sunpetal Herb");
        assertThat(found.get().getQuantity()).isEqualTo(5);
    }

    @Test
    void findByCampaignIdAndUserIdAndCategoryReturnsOnlyIngredientsCategory() {
        CatalogItem herb = catalogItemRepository.save(
                new CatalogItem(null, "Sunpetal Herb", null, ItemType.INGREDIENTS, Rarity.COMMON, 0.1));
        CatalogItem sword = catalogItemRepository.save(
                new CatalogItem(null, "Iron Sword", null, ItemType.GEAR, Rarity.COMMON, 3.0));

        playerIngredientHoldingRepository.save(new PlayerIngredientHolding(null, 1L, 10L, herb, 3));
        playerIngredientHoldingRepository.save(new PlayerIngredientHolding(null, 1L, 10L, sword, 1));
        playerIngredientHoldingRepository.save(new PlayerIngredientHolding(null, 1L, 20L, herb, 7));
        playerIngredientHoldingRepository.save(new PlayerIngredientHolding(null, 2L, 10L, herb, 9));

        List<PlayerIngredientHolding> result = playerIngredientHoldingRepository
                .findByCampaignIdAndUserIdAndCatalogItem_ItemType(1L, 10L, ItemType.INGREDIENTS);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getCatalogItem().getName()).isEqualTo("Sunpetal Herb");
    }

    @Test
    void findByCampaignIdAndUserIdAndCatalogItemIdReturnsSingleMatch() {
        CatalogItem herb = catalogItemRepository.save(
                new CatalogItem(null, "Sunpetal Herb", null, ItemType.INGREDIENTS, Rarity.COMMON, 0.1));
        playerIngredientHoldingRepository.save(new PlayerIngredientHolding(null, 1L, 10L, herb, 4));

        Optional<PlayerIngredientHolding> found = playerIngredientHoldingRepository
                .findByCampaignIdAndUserIdAndCatalogItem_Id(1L, 10L, herb.getId());

        assertThat(found).isPresent();
        assertThat(found.get().getQuantity()).isEqualTo(4);
    }

    @Test
    void rejectsDuplicateCampaignUserCatalogItemTriple() {
        CatalogItem herb = catalogItemRepository.save(
                new CatalogItem(null, "Sunpetal Herb", null, ItemType.INGREDIENTS, Rarity.COMMON, 0.1));
        playerIngredientHoldingRepository.saveAndFlush(new PlayerIngredientHolding(null, 1L, 10L, herb, 3));

        PlayerIngredientHolding duplicate = new PlayerIngredientHolding(null, 1L, 10L, herb, 5);

        assertThatThrownBy(() -> playerIngredientHoldingRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
