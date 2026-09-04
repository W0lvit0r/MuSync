package org.wolvitor.dtos.Inventory;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.ItemCategory;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class CreateCatalogItemRequestDTO {
    private String name;
    private String description;
    private ItemCategory category;
    private String rarity;
    private Double weight;
}
