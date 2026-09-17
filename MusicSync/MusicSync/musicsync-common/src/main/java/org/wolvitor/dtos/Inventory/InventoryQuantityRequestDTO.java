package org.wolvitor.dtos.Inventory;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// How many pieces of an inventory entry to remove or move to the party.
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class InventoryQuantityRequestDTO {
    private Integer quantity;
}
