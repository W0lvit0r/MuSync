package org.wolvitor.dtos.Inventory;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

// Creates a GENERAL_ITEM. Armor and weapons get their own request shape in
// the item model rework (MUSYNC-190).
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class CreateCatalogItemRequestDTO {
    private String name;
    private String description;
    private ItemType itemType;
    private Rarity rarity;
    private Double weight;
}
