package org.wolvitor.CharacterSheet.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.DefenseEntry;
import org.wolvitor.CharacterSheet.repos.CharacterClassEntryRepository;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.Inventory.services.CharacterInventoryService;
import org.wolvitor.dtos.CharacterSheet.CharacterConditionDTO;
import org.wolvitor.enums.ConditionImmunitySource;
import org.wolvitor.enums.ConditionSource;
import org.wolvitor.enums.Conditions;
import org.wolvitor.enums.DefenseTypes;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

// The conditions a character has, and why (MUSYNC-257). A character-scoped
// projection of data that lives in three places: character_conditions (what
// someone toggled), character_defenses (immunity from the sheet) and the
// campaign class tree reached through Class.campaignClass (features that grant
// or confer immunity to a condition).
//
// Deliberately mirrors CharacterActionService, which projects the same class
// tree for Actions -- the permission rule, the level filter and the null-level
// rule are all lifted from it rather than reinvented.
@Service
@RequiredArgsConstructor
public class CharacterConditionService {

    // EXHAUSTION is not trackable yet: Strain/Tenacity are the homebrew
    // replacement and their relationship to it is unsettled. It stays in the
    // Conditions enum -- it is also a Defendables value written by
    // BattleDefensesImporter, and it backs the DM's condition-effect dropdown.
    // Filtering it here keeps restoring it to a one-line change.
    static final Set<Conditions> HIDDEN = EnumSet.of(Conditions.EXHAUSTION);

    private final CharacterInventoryService characterInventoryService;
    private final CharacterRepository characterRepository;
    private final CharacterClassEntryRepository characterClassEntryRepository;

    public ResponseEntity<?> listCharacterConditions(Long campaignId, Long userId, Long characterId) {
        Object accessOrError = characterInventoryService.findCharacter(campaignId, characterId);
        if (accessOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        CharacterInventoryService.CharacterAccess access =
                (CharacterInventoryService.CharacterAccess) accessOrError;
        if (!access.isOwner(userId) && !access.isDm(userId)) {
            return CharacterInventoryService.forbidden(
                    "only the character's owner or the campaign's DM can view this character's conditions");
        }
        return ResponseEntity.ok(project(access.character()));
    }

    List<CharacterConditionDTO> project(Character character) {
        return Arrays.stream(Conditions.values())
                .filter(condition -> !HIDDEN.contains(condition))
                .map(condition -> rowFor(character, condition))
                .toList();
    }

    private CharacterConditionDTO rowFor(Character character, Conditions condition) {
        CharacterConditionDTO row = new CharacterConditionDTO();
        row.setCondition(condition);
        if (character.getConditions().contains(condition)) {
            row.setApplied(true);
            row.setSource(ConditionSource.MANUAL);
        }
        if (hasImmunityDefense(character, condition)) {
            row.setImmune(true);
            row.setImmuneSource(ConditionImmunitySource.DEFENSE);
        }
        return row;
    }

    // Compared by enum name, not identity: Defendables is the flattened
    // damage-types-plus-conditions enum, so its FRIGHTENED is a different
    // constant from Conditions.FRIGHTENED.
    private static boolean hasImmunityDefense(Character character, Conditions condition) {
        return character.getDefenses().stream()
                .filter(defense -> defense.getDefenseType() == DefenseTypes.IMMUNITY)
                .map(DefenseEntry::getDefendable)
                .anyMatch(defendable -> defendable != null && defendable.name().equals(condition.name()));
    }
}
