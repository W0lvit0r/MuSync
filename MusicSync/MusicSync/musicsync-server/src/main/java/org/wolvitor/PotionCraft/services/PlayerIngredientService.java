package org.wolvitor.PotionCraft.services;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.wolvitor.PotionCraft.entities.PlayerIngredientHolding;
import org.wolvitor.PotionCraft.repos.PlayerIngredientHoldingRepository;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.dtos.common.CatalogItemDTO;
import org.wolvitor.dtos.PotionCraft.PlayerIngredientDTO;
import org.wolvitor.enums.ItemCategory;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PlayerIngredientService {

    @Autowired
    private final PlayerIngredientHoldingRepository playerIngredientHoldingRepository;

    public List<PlayerIngredientDTO> getIngredientHoldings(Long campaignId, Long userId) {
        return playerIngredientHoldingRepository
                .findByCampaignIdAndUserIdAndCatalogItem_Category(campaignId, userId, ItemCategory.INGREDIENTS)
                .stream()
                .map(this::toDto)
                .toList();
    }

    private PlayerIngredientDTO toDto(PlayerIngredientHolding entity) {
        PlayerIngredientDTO dto = new PlayerIngredientDTO();
        dto.setCatalogItem(toCatalogItemDto(entity.getCatalogItem()));
        dto.setQuantity(entity.getQuantity());
        return dto;
    }

    private CatalogItemDTO toCatalogItemDto(CatalogItem entity) {
        if (entity == null) {
            return null;
        }
        CatalogItemDTO dto = new CatalogItemDTO();
        dto.setId(entity.getId());
        dto.setName(entity.getName());
        dto.setDescription(entity.getDescription());
        dto.setCategory(entity.getCategory());
        dto.setRarity(entity.getRarity());
        dto.setWeight(entity.getWeight());
        return dto;
    }
}
