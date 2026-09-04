package org.wolvitor.dtos.common;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.ItemCategory;

@Getter
@Setter
@NoArgsConstructor
public class CatalogItemDTO {
    private Long id;

    private String name;

    private String description;

    private ItemCategory category;

    private String rarity;

    private Double weight;

    private Long campaignId;

    // Same rationale as CatalogItem's constructor: kept at the old 6-arg
    // shape so existing call sites (RecipeControllerTest,
    // PlayerIngredientControllerTest) keep compiling unchanged.
    public CatalogItemDTO(Long id, String name, String description, ItemCategory category, String rarity, Double weight) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.category = category;
        this.rarity = rarity;
        this.weight = weight;
    }
}
