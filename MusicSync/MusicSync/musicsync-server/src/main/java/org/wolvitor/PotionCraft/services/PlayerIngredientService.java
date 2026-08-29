package org.wolvitor.PotionCraft.services;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.wolvitor.PotionCraft.entities.PlayerIngredientHolding;
import org.wolvitor.PotionCraft.repos.PlayerIngredientHoldingRepository;
import org.wolvitor.common.utils.CatalogItemMapper;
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
        dto.setCatalogItem(CatalogItemMapper.toDto(entity.getCatalogItem()));
        dto.setQuantity(entity.getQuantity());
        return dto;
    }
}
