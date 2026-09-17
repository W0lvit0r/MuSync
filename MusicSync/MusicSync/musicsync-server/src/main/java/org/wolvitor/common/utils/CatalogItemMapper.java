package org.wolvitor.common.utils;

import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.dtos.common.CatalogItemDTO;

public class CatalogItemMapper {

    private CatalogItemMapper() {
    }

    public static CatalogItemDTO toDto(CatalogItem entity) {
        if (entity == null) {
            return null;
        }
        CatalogItemDTO dto = new CatalogItemDTO();
        dto.setId(entity.getId());
        dto.setName(entity.getName());
        dto.setDescription(entity.getDescription());
        dto.setCategory(entity.getCategory());
        dto.setItemType(entity.getItemType());
        dto.setRarity(entity.getRarity());
        dto.setWeight(entity.getWeight());
        dto.setCampaignId(entity.getCampaignId());
        return dto;
    }
}
