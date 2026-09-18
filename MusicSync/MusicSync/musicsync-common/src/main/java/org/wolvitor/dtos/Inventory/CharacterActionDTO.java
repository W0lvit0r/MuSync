package org.wolvitor.dtos.Inventory;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.dtos.Classes.ActionDTO;
import org.wolvitor.enums.ActionSourceType;
import org.wolvitor.enums.RegainAt;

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
    // Feature-side fields: set on a FEATURE row, null on an ITEM row, exactly
    // as inventoryEntryId/catalogItemId/itemName are set on an ITEM row and
    // null on a FEATURE row.
    private Long featureId;
    private String featureName;
    // Both null unless the Feature is limited-use; both-or-neither, matching
    // the rule ClassManagementService enforces on write.
    private Integer featureMaxUses;
    private RegainAt featureRegainAt;
    private ActionDTO action;
}
