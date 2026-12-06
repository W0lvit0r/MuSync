package org.wolvitor.PotionCraft.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.wolvitor.PotionCraft.entities.PlayerIngredientHolding;
import org.wolvitor.PotionCraft.repos.PlayerIngredientHoldingRepository;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.dtos.PotionCraft.PlayerIngredientDTO;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlayerIngredientServiceTest {

    @Mock
    private PlayerIngredientHoldingRepository playerIngredientHoldingRepository;

    @InjectMocks
    private PlayerIngredientService playerIngredientService;

    @Test
    void mapsHoldingsToDto() {
        CatalogItem herb = new CatalogItem(1L, "Sunpetal Herb", "A common healing herb.", ItemType.INGREDIENTS, Rarity.COMMON, 0.1);
        PlayerIngredientHolding holding = new PlayerIngredientHolding(10L, 5L, 1L, herb, 3);

        when(playerIngredientHoldingRepository.findByCampaignIdAndUserIdAndCatalogItem_ItemType(eq(5L), eq(1L), eq(ItemType.INGREDIENTS)))
                .thenReturn(List.of(holding));

        List<PlayerIngredientDTO> result = playerIngredientService.getIngredientHoldings(5L, 1L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getQuantity()).isEqualTo(3);
        assertThat(result.get(0).getCatalogItem().getId()).isEqualTo(1L);
        assertThat(result.get(0).getCatalogItem().getName()).isEqualTo("Sunpetal Herb");
        assertThat(result.get(0).getCatalogItem().getDescription()).isEqualTo("A common healing herb.");
        assertThat(result.get(0).getCatalogItem().getItemType()).isEqualTo(ItemType.INGREDIENTS);
        assertThat(result.get(0).getCatalogItem().getRarity()).isEqualTo(Rarity.COMMON);
        assertThat(result.get(0).getCatalogItem().getWeight()).isEqualTo(0.1);
    }

    @Test
    void returnsEmptyListWhenNoHoldings() {
        when(playerIngredientHoldingRepository.findByCampaignIdAndUserIdAndCatalogItem_ItemType(eq(5L), eq(1L), eq(ItemType.INGREDIENTS)))
                .thenReturn(List.of());

        List<PlayerIngredientDTO> result = playerIngredientService.getIngredientHoldings(5L, 1L);

        assertThat(result).isEmpty();
    }
}
