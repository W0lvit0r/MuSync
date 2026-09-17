package org.wolvitor.Inventory.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.services.AbilityDtoMapper;
import org.wolvitor.Inventory.entities.InventoryItem;
import org.wolvitor.Inventory.repos.InventoryItemRepository;
import org.wolvitor.dtos.Inventory.CharacterActionDTO;
import org.wolvitor.enums.ActionSourceType;

import java.util.Comparator;
import java.util.List;

// The Actions a character has because of their inventory (MUSYNC-231): one set
// per inventory entry (a stack of five daggers gives one Dagger attack),
// attunement-only Actions only while the entry is attuned. Party Inventory
// entries have no character and never contribute. Class Feature Actions are
// not part of this list yet.
@Service
@RequiredArgsConstructor
public class CharacterActionService {

    // The weapon attack first, then the item's other Actions in creation order.
    private static final Comparator<Action> ACTION_ORDER = Comparator
            .comparing((Action action) -> !action.isWeaponAttack())
            .thenComparing(Action::getId, Comparator.nullsLast(Comparator.naturalOrder()));

    private final CharacterInventoryService characterInventoryService;
    private final InventoryItemRepository inventoryItemRepository;

    public ResponseEntity<?> listCharacterActions(Long campaignId, Long userId, Long characterId) {
        Object accessOrError = characterInventoryService.findCharacter(campaignId, characterId);
        if (accessOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        CharacterInventoryService.CharacterAccess access = (CharacterInventoryService.CharacterAccess) accessOrError;
        if (!access.isOwner(userId) && !access.isDm(userId)) {
            return CharacterInventoryService.forbidden(
                    "only the character's owner or the campaign's DM can view this character's actions");
        }
        List<CharacterActionDTO> actions = inventoryItemRepository.findByCharacterIdOrderByIdAsc(characterId).stream()
                .flatMap(entry -> entry.getCatalogItem().getActions().stream()
                        .filter(action -> !action.isRequiresAttunement() || entry.isAttuned())
                        .sorted(ACTION_ORDER)
                        .map(action -> toDto(entry, action)))
                .toList();
        return ResponseEntity.ok(actions);
    }

    private static CharacterActionDTO toDto(InventoryItem entry, Action action) {
        return new CharacterActionDTO(ActionSourceType.ITEM, entry.getId(), entry.getCatalogItem().getId(),
                entry.getCatalogItem().getName(), AbilityDtoMapper.toDto(action));
    }
}
