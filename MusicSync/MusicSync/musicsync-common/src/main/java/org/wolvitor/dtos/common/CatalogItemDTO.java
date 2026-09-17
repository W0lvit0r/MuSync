package org.wolvitor.dtos.common;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.ItemCategory;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

@Getter
@Setter
@NoArgsConstructor
public class CatalogItemDTO {
    private Long id;

    private String name;

    private String description;

    private ItemCategory category;

    // Only set for GENERAL_ITEM.
    private ItemType itemType;

    private Rarity rarity;

    private Double weight;

    private Long campaignId;

    // Same rationale as CatalogItem's constructor: the 6-arg shape existing
    // tests use; always a GENERAL_ITEM.
    public CatalogItemDTO(Long id, String name, String description, ItemType itemType, Rarity rarity, Double weight) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.category = ItemCategory.GENERAL_ITEM;
        this.itemType = itemType;
        this.rarity = rarity;
        this.weight = weight;
    }
}
