package org.wolvitor.dtos.Inventory;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.dtos.Classes.ActionDTO;
import org.wolvitor.enums.ActionSourceType;

// One Action a character has, with where it comes from.
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class CharacterActionDTO {
    private ActionSourceType sourceType;
    private Long inventoryEntryId;
    private Long catalogItemId;
    private String itemName;
    private ActionDTO action;
}
