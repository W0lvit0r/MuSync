package org.wolvitor.dtos.Inventory;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.dtos.common.CatalogItemDTO;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class InventoryItemDTO {
    private Long id;
    private Long campaignId;
    private Long userId;
    private CatalogItemDTO catalogItem;
    private Integer quantity;
    // Null for Party Inventory entries.
    private Long characterId;
    private boolean attuned;
}
