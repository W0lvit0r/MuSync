package org.wolvitor.Inventory.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.repos.ActionRepository;
import org.wolvitor.Classes.repos.PassiveRepository;
import org.wolvitor.Classes.services.ActionPassiveRules;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.common.utils.CampaignAuthUtils;
import org.wolvitor.common.utils.CatalogItemMapper;
import org.wolvitor.dtos.Classes.ActionRequestDTO;
import org.wolvitor.dtos.Classes.EffectRequestDTO;
import org.wolvitor.dtos.Classes.PassiveRequestDTO;
import org.wolvitor.enums.EffectType;

import java.util.ArrayList;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

// Actions, Passives and Effects owned by a catalog item (MUSYNC-221). Same
// rules as the class routes (ActionPassiveRules); DM-only, campaign items
// only; every mutation answers with the refreshed item.
@Service
@RequiredArgsConstructor
public class ItemAbilityService {

    private final CampaignRepository campaignRepository;
    private final CatalogItemRepository catalogItemRepository;
    private final ActionRepository actionRepository;
    private final PassiveRepository passiveRepository;
    private final ActionPassiveRules actionPassiveRules;

    // --- Actions ---

    public ResponseEntity<?> addAction(Long campaignId, Long userId, Long itemId, ActionRequestDTO request) {
        Object itemOrError = findEditableItem(campaignId, userId, itemId);
        if (itemOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        CatalogItem item = (CatalogItem) itemOrError;
        ResponseEntity<?> validation = validateAction(item, request);
        if (validation != null) {
            return validation;
        }
        Object parentOrError = actionPassiveRules.resolveParent(request.getParentActionId(), null, ownedBy(item), "item");
        if (parentOrError instanceof ResponseEntity<?> error) {
            return error;
        }

        boolean isAttack = Boolean.TRUE.equals(request.getAttack());
        Action action = new Action(null, null, request.getActionType(), isAttack, request.getDescription(),
                (Action) parentOrError, request.getMainAbility(), request.getRange(), request.getDurationAmount(),
                request.getDurationUnit(), new ArrayList<>());
        action.setCatalogItem(item);
        action.setName(request.getName().trim());
        action.setRequiresAttunement(Boolean.TRUE.equals(request.getRequiresAttunement()));
        action.setAttackModifier(isAttack ? request.getAttackModifier() : null);
        if (isAttack) {
            action.setDamages(actionPassiveRules.buildDamages(request.getDamages(), action));
        }
        Action saved = actionRepository.save(action);
        item.getActions().add(saved);
        return ResponseEntity.status(HttpStatus.CREATED).body(CatalogItemMapper.toDto(item));
    }

    public ResponseEntity<?> editAction(Long campaignId, Long userId, Long itemId, Long actionId, ActionRequestDTO request) {
        Object itemOrError = findEditableItem(campaignId, userId, itemId);
        if (itemOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        CatalogItem item = (CatalogItem) itemOrError;
        Optional<Action> actionOptional = findAction(item, actionId);
        if (actionOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (actionOptional.get().isWeaponAttack()) {
            return badRequest("the weapon attack is generated from the weapon's stats and can't be edited or removed");
        }
        ResponseEntity<?> validation = validateAction(item, request);
        if (validation == null) {
            validation = actionPassiveRules.validateSubActionRules(actionId, request);
        }
        if (validation != null) {
            return validation;
        }
        Object parentOrError = actionPassiveRules.resolveParent(request.getParentActionId(), actionId, ownedBy(item), "item");
        if (parentOrError instanceof ResponseEntity<?> error) {
            return error;
        }

        Action action = actionOptional.get();
        actionPassiveRules.applyActionEdit(action, request, (Action) parentOrError);
        action.setRequiresAttunement(Boolean.TRUE.equals(request.getRequiresAttunement()));
        actionRepository.save(action);
        return ResponseEntity.ok(CatalogItemMapper.toDto(item));
    }

    public ResponseEntity<?> removeAction(Long campaignId, Long userId, Long itemId, Long actionId) {
        Object itemOrError = findEditableItem(campaignId, userId, itemId);
        if (itemOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        CatalogItem item = (CatalogItem) itemOrError;
        Optional<Action> actionOptional = findAction(item, actionId);
        if (actionOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (actionOptional.get().isWeaponAttack()) {
            return badRequest("the weapon attack is generated from the weapon's stats and can't be edited or removed");
        }
        // Same as the class route: sub-actions become top-level actions, and
        // that has to happen before the parent is orphaned.
        Action toRemove = actionOptional.get();
        item.getActions().stream()
                .filter(a -> a.getParentAction() != null && a.getParentAction().getId().equals(toRemove.getId()))
                .forEach(a -> a.setParentAction(null));
        item.getActions().remove(toRemove);
        catalogItemRepository.save(item);
        return ResponseEntity.ok(CatalogItemMapper.toDto(item));
    }

    // --- Passives ---

    public ResponseEntity<?> addPassive(Long campaignId, Long userId, Long itemId, PassiveRequestDTO request) {
        Object itemOrError = findEditableItem(campaignId, userId, itemId);
        if (itemOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        CatalogItem item = (CatalogItem) itemOrError;
        ResponseEntity<?> validation = validatePassive(item, request);
        if (validation != null) {
            return validation;
        }
        Passive passive = new Passive(null, null, request.getName(), request.getDescription(),
                new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        passive.setCatalogItem(item);
        passive.setRequiresAttunement(Boolean.TRUE.equals(request.getRequiresAttunement()));
        Passive saved = passiveRepository.save(passive);
        item.getPassives().add(saved);
        return ResponseEntity.status(HttpStatus.CREATED).body(CatalogItemMapper.toDto(item));
    }

    public ResponseEntity<?> editPassive(Long campaignId, Long userId, Long itemId, Long passiveId, PassiveRequestDTO request) {
        Object itemOrError = findEditableItem(campaignId, userId, itemId);
        if (itemOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        CatalogItem item = (CatalogItem) itemOrError;
        Optional<Passive> passiveOptional = findPassive(item, passiveId);
        if (passiveOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        ResponseEntity<?> validation = validatePassive(item, request);
        if (validation != null) {
            return validation;
        }
        Passive passive = passiveOptional.get();
        passive.setName(request.getName());
        passive.setDescription(request.getDescription());
        passive.setRequiresAttunement(Boolean.TRUE.equals(request.getRequiresAttunement()));
        passiveRepository.save(passive);
        return ResponseEntity.ok(CatalogItemMapper.toDto(item));
    }

    public ResponseEntity<?> removePassive(Long campaignId, Long userId, Long itemId, Long passiveId) {
        Object itemOrError = findEditableItem(campaignId, userId, itemId);
        if (itemOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        CatalogItem item = (CatalogItem) itemOrError;
        Optional<Passive> passiveOptional = findPassive(item, passiveId);
        if (passiveOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        // orphanRemoval on CatalogItem.passives (and the Effect lists) cascades.
        item.getPassives().remove(passiveOptional.get());
        catalogItemRepository.save(item);
        return ResponseEntity.ok(CatalogItemMapper.toDto(item));
    }

    // --- Effects ---

    public ResponseEntity<?> addEffect(Long campaignId, Long userId, Long itemId, Long passiveId, EffectRequestDTO request) {
        Object itemOrError = findEditableItem(campaignId, userId, itemId);
        if (itemOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        CatalogItem item = (CatalogItem) itemOrError;
        Optional<Passive> passiveOptional = findPassive(item, passiveId);
        if (passiveOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        ResponseEntity<?> error = actionPassiveRules.addEffect(passiveOptional.get(), request, item.getCampaignId());
        if (error != null) {
            return error;
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(CatalogItemMapper.toDto(item));
    }

    public ResponseEntity<?> editEffect(Long campaignId, Long userId, Long itemId, Long passiveId,
                                        String effectTypeRaw, Long effectId, EffectRequestDTO request) {
        ResponseEntity<?> accessError = checkDm(campaignId, userId);
        if (accessError != null) {
            return accessError;
        }
        Object effectTypeOrError = actionPassiveRules.resolveEffectType(effectTypeRaw);
        if (effectTypeOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        EffectType effectType = (EffectType) effectTypeOrError;
        if (request.getEffectType() != effectType) {
            return badRequest("effectType in the URL must match effectType in the request body");
        }
        Object itemOrError = findEditableItem(campaignId, userId, itemId);
        if (itemOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        CatalogItem item = (CatalogItem) itemOrError;
        Optional<Passive> passiveOptional = findPassive(item, passiveId);
        if (passiveOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        ResponseEntity<?> error = actionPassiveRules.editEffect(passiveOptional.get(), effectType, effectId, request,
                item.getCampaignId());
        if (error != null) {
            return error;
        }
        return ResponseEntity.ok(CatalogItemMapper.toDto(item));
    }

    public ResponseEntity<?> removeEffect(Long campaignId, Long userId, Long itemId, Long passiveId,
                                          String effectTypeRaw, Long effectId) {
        ResponseEntity<?> accessError = checkDm(campaignId, userId);
        if (accessError != null) {
            return accessError;
        }
        Object effectTypeOrError = actionPassiveRules.resolveEffectType(effectTypeRaw);
        if (effectTypeOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        Object itemOrError = findEditableItem(campaignId, userId, itemId);
        if (itemOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        CatalogItem item = (CatalogItem) itemOrError;
        Optional<Passive> passiveOptional = findPassive(item, passiveId);
        if (passiveOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Passive passive = passiveOptional.get();
        ResponseEntity<?> error = actionPassiveRules.removeEffect(passive, (EffectType) effectTypeOrError, effectId);
        if (error != null) {
            return error;
        }
        passiveRepository.save(passive);
        return ResponseEntity.ok(CatalogItemMapper.toDto(item));
    }

    // --- helpers ---

    private ResponseEntity<?> validateAction(CatalogItem item, ActionRequestDTO request) {
        ResponseEntity<?> validation = actionPassiveRules.validateActionRequest(request);
        if (validation != null) {
            return validation;
        }
        // Mirrors how requiresAttunement is rejected on the class routes:
        // useCost (seeding spec D3) is a feature-action concept only. Left
        // null here (rather than "1 always"), applyActionEdit's own null ->
        // 1 default still keeps an edited item action at useCost 1.
        if (request.getUseCost() != null) {
            return badRequest("useCost is only allowed on feature actions");
        }
        return validateAttunement(item, request.getRequiresAttunement());
    }

    private ResponseEntity<?> validatePassive(CatalogItem item, PassiveRequestDTO request) {
        ResponseEntity<?> validation = actionPassiveRules.validatePassiveRequest(request);
        if (validation != null) {
            return validation;
        }
        return validateAttunement(item, request.getRequiresAttunement());
    }

    private ResponseEntity<?> validateAttunement(CatalogItem item, Boolean requiresAttunement) {
        if (Boolean.TRUE.equals(requiresAttunement) && !item.isAttunable()) {
            return badRequest("requiresAttunement is only allowed on attunable items");
        }
        return null;
    }

    private static Predicate<Action> ownedBy(CatalogItem item) {
        return candidate -> candidate.getCatalogItem() != null && candidate.getCatalogItem().getId().equals(item.getId());
    }

    // Returns the item or the ResponseEntity to send: 404 campaign, 403 not
    // the DM, 404 unknown/foreign item, 403 global item.
    private Object findEditableItem(Long campaignId, Long userId, Long itemId) {
        ResponseEntity<?> accessError = checkDm(campaignId, userId);
        if (accessError != null) {
            return accessError;
        }
        Optional<CatalogItem> itemOptional = catalogItemRepository.findById(itemId)
                .filter(item -> item.getCampaignId() == null || item.getCampaignId().equals(campaignId));
        if (itemOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (itemOptional.get().getCampaignId() == null) {
            return forbidden("global items can't be changed");
        }
        return itemOptional.get();
    }

    private ResponseEntity<?> checkDm(Long campaignId, Long userId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can manage item actions and passives");
        }
        return null;
    }

    private static Optional<Action> findAction(CatalogItem item, Long actionId) {
        return item.getActions().stream().filter(a -> a.getId().equals(actionId)).findFirst();
    }

    private static Optional<Passive> findPassive(CatalogItem item, Long passiveId) {
        return item.getPassives().stream().filter(p -> p.getId().equals(passiveId)).findFirst();
    }

    private static ResponseEntity<?> badRequest(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }

    private static ResponseEntity<?> forbidden(String message) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", message));
    }
}
