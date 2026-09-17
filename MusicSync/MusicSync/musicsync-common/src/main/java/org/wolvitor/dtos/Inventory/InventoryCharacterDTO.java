package org.wolvitor.dtos.Inventory;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// One entry of the inventory view's character picker (MUSYNC-226).
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class InventoryCharacterDTO {
    private Long characterId;
    private String name;
    private Long ownerId;
    private String ownerName;
}
