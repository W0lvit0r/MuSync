package org.wolvitor.dtos.Inventory;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.dtos.Classes.ActionDTO;
import org.wolvitor.dtos.Classes.UseRowDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ActionSourceType;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.UsesSource;

import java.util.List;

// One Action a character has, with where it comes from.
// No @AllArgsConstructor: every construction site uses the no-arg
// constructor plus setters, and a positional constructor is a footgun that
// silently breaks callers whenever a field is added or reordered.
@Getter
@Setter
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
    // I4: the formula fields behind featureMaxUses' legacy flat-count alias
    // (FeatureDtoMapper.legacyMaxUses), added additively so a client that
    // reads the real uses model doesn't have to reverse-engineer it from
    // featureMaxUses/featureRegainAt alone. Same null rule as those two:
    // set on a FEATURE row, null on an ITEM row.
    private UsesSource usesSource;
    private Integer usesFlat;
    private Ability usesAbility;
    private Integer usesPerLevelMultiplier;
    private List<UseRowDTO> useRows;
    // The class entry (character_classes row) the Feature came through, and
    // that entry's campaign class name -- so a multiclassed character's rows
    // can be grouped and labeled by class. Feature-side, same null rule as
    // featureId etc.
    private Long classEntryId;
    private String className;
    // Species A1: set on rows granted by the character's linked species
    // (classEntryId is then null and className holds the species' name).
    private Long speciesId;
    // Feats A3: set on rows granted by a linked feat (classEntryId is then
    // null and className holds the feat's name). characterFeatId tells two
    // copies of a repeatable feat apart; the sheet keys rows on it.
    private Long featId;
    private Long characterFeatId;
    // E2 sheet parity: spent uses for this row's counter (CharacterUseState,
    // matched by featureId + characterFeatId). Null when no counter row
    // exists yet -- the FE treats null the same as 0 spent. Feature-side,
    // same null rule as featureId etc; never set on an ITEM row.
    private Integer featureUsed;
    private ActionDTO action;
}
