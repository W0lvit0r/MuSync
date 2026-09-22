package org.wolvitor.Classes.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeatureRoot;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.repos.ActionRepository;
import org.wolvitor.Classes.repos.FeatureRepository;
import org.wolvitor.Classes.repos.PassiveRepository;
import org.wolvitor.dtos.Classes.ActionRequestDTO;
import org.wolvitor.dtos.Classes.EffectRequestDTO;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Classes.PassiveRequestDTO;
import org.wolvitor.enums.EffectType;

import java.util.ArrayList;
import java.util.Map;
import java.util.Optional;

// The post-lookup half of every feature/action/passive/effect mutation on a
// FeatureRoot (CharacterClass or Subclass), shared by ClassManagementService
// and (Task 5) the subclass service. Pre-lookup checks (campaign 404, DM
// 403, class lookup, and the field validations the ordering rule pins to
// running before the feature lookup) stay with the caller; each method here
// returns null on success or the error ResponseEntity to send as-is. Moved
// unchanged from ClassManagementService (Task 2).
@Component
@RequiredArgsConstructor
public class FeatureTreeOperations {

    private final FeatureRepository featureRepository;
    private final ActionRepository actionRepository;
    private final PassiveRepository passiveRepository;
    private final ActionPassiveRules actionPassiveRules;

    // Top-level features and their options.
    public Optional<Feature> findInTree(FeatureRoot root, Long featureId) {
        for (Feature feature : root.getFeatures()) {
            if (feature.getId().equals(featureId)) {
                return Optional.of(feature);
            }
            for (Feature option : feature.getOptions()) {
                if (option.getId().equals(featureId)) {
                    return Optional.of(option);
                }
            }
        }
        return Optional.empty();
    }

    public ResponseEntity<?> addFeature(FeatureRoot root, FeatureRequestDTO request) {
        Feature feature = new Feature(null, null, request.getLevel(), request.getDescription(),
                request.getMaxUses(), request.getRegainAt(), new ArrayList<>(), new ArrayList<>());
        feature.setName(request.getName().trim());
        root.adopt(feature);
        Feature saved = featureRepository.save(feature);
        root.getFeatures().add(saved);

        return null;
    }

    public ResponseEntity<?> editFeature(FeatureRoot root, Long featureId, FeatureRequestDTO request) {
        Optional<Feature> featureOptional = findInTree(root, featureId);
        if (featureOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Feature feature = featureOptional.get();
        feature.setLevel(request.getLevel());
        feature.setDescription(request.getDescription());
        feature.setName(request.getName().trim());
        feature.setMaxUses(request.getMaxUses());
        feature.setRegainAt(request.getRegainAt());
        featureRepository.save(feature);

        return null;
    }

    @Transactional
    public ResponseEntity<?> removeFeature(FeatureRoot root, Long featureId) {
        Optional<Feature> featureOptional = findInTree(root, featureId);
        if (featureOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Feature feature = featureOptional.get();
        if (feature.getParentFeature() != null) {
            feature.getParentFeature().getOptions().remove(feature);
        } else {
            root.getFeatures().remove(feature);
        }
        featureRepository.delete(feature);
        return null;
    }

    public ResponseEntity<?> addAction(FeatureRoot root, Long featureId, ActionRequestDTO request) {
        Optional<Feature> featureOptional = findInTree(root, featureId);
        if (featureOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Feature feature = featureOptional.get();

        if (Boolean.TRUE.equals(request.getRequiresAttunement())) {
            return badRequest("requiresAttunement is only allowed on item actions");
        }
        ResponseEntity<?> fieldValidation = actionPassiveRules.validateActionRequest(request);
        if (fieldValidation != null) {
            return fieldValidation;
        }
        Object parentOrError = actionPassiveRules.resolveParent(request.getParentActionId(), null,
                candidate -> candidate.getFeature() != null && candidate.getFeature().getId().equals(feature.getId()), "feature");
        if (parentOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        Action parent = (Action) parentOrError;

        boolean isAttack = Boolean.TRUE.equals(request.getAttack());
        Action action = new Action(null, feature, request.getActionType(), isAttack, request.getDescription(), parent,
                request.getMainAbility(), request.getRange(), request.getDurationAmount(), request.getDurationUnit(), new ArrayList<>());
        action.setName(request.getName().trim());
        action.setAttackModifier(isAttack ? request.getAttackModifier() : null);
        if (isAttack) {
            action.setDamages(actionPassiveRules.buildDamages(request.getDamages(), action));
        }
        Action saved = actionRepository.save(action);
        feature.getActions().add(saved);

        return null;
    }

    public ResponseEntity<?> editAction(FeatureRoot root, Long featureId, Long actionId, ActionRequestDTO request) {
        Optional<Feature> featureOptional = findInTree(root, featureId);
        if (featureOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Feature feature = featureOptional.get();
        Optional<Action> actionOptional = feature.getActions().stream().filter(a -> a.getId().equals(actionId)).findFirst();
        if (actionOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Action action = actionOptional.get();

        if (Boolean.TRUE.equals(request.getRequiresAttunement())) {
            return badRequest("requiresAttunement is only allowed on item actions");
        }
        ResponseEntity<?> fieldValidation = actionPassiveRules.validateActionRequest(request);
        if (fieldValidation != null) {
            return fieldValidation;
        }
        ResponseEntity<?> subActionValidation = actionPassiveRules.validateSubActionRules(actionId, request);
        if (subActionValidation != null) {
            return subActionValidation;
        }
        Object parentOrError = actionPassiveRules.resolveParent(request.getParentActionId(), actionId,
                candidate -> candidate.getFeature() != null && candidate.getFeature().getId().equals(feature.getId()), "feature");
        if (parentOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        Action parent = (Action) parentOrError;

        actionPassiveRules.applyActionEdit(action, request, parent);
        actionRepository.save(action);

        return null;
    }

    public ResponseEntity<?> removeAction(FeatureRoot root, Long featureId, Long actionId) {
        Optional<Feature> featureOptional = findInTree(root, featureId);
        if (featureOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Feature feature = featureOptional.get();
        Optional<Action> actionOptional = feature.getActions().stream().filter(a -> a.getId().equals(actionId)).findFirst();
        if (actionOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        // orphanRemoval=true on Feature.actions (and Action.damages beneath
        // it) cascades this delete. Any Sub-Action pointing at this one as
        // its parentAction is left with parentAction=null (a plain @ManyToOne
        // FK, not a cascade-owning side) rather than being deleted itself --
        // deleting a "Top" container never silently deletes its children.
        // That reparenting-to-null must happen explicitly and be saved
        // *before* the parent is orphaned: leaving a child's in-memory
        // parentAction pointing at an about-to-be-deleted instance throws
        // TransientObjectException on flush instead of just working.
        Action toRemove = actionOptional.get();
        feature.getActions().stream()
                .filter(a -> a.getParentAction() != null && a.getParentAction().getId().equals(toRemove.getId()))
                .forEach(a -> a.setParentAction(null));
        feature.getActions().remove(toRemove);
        featureRepository.save(feature);

        return null;
    }

    public ResponseEntity<?> addPassive(FeatureRoot root, Long featureId, PassiveRequestDTO request) {
        Optional<Feature> featureOptional = findInTree(root, featureId);
        if (featureOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Feature feature = featureOptional.get();

        Passive passive = new Passive(null, feature, request.getName(), request.getDescription(),
                new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        Passive saved = passiveRepository.save(passive);
        feature.getPassives().add(saved);

        return null;
    }

    public ResponseEntity<?> editPassive(FeatureRoot root, Long featureId, Long passiveId, PassiveRequestDTO request) {
        Optional<Feature> featureOptional = findInTree(root, featureId);
        if (featureOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Feature feature = featureOptional.get();
        Optional<Passive> passiveOptional = findPassiveInFeature(feature, passiveId);
        if (passiveOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Passive passive = passiveOptional.get();
        passive.setName(request.getName());
        passive.setDescription(request.getDescription());
        passiveRepository.save(passive);

        return null;
    }

    public ResponseEntity<?> removePassive(FeatureRoot root, Long featureId, Long passiveId) {
        Optional<Feature> featureOptional = findInTree(root, featureId);
        if (featureOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Feature feature = featureOptional.get();
        Optional<Passive> passiveOptional = findPassiveInFeature(feature, passiveId);
        if (passiveOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        // orphanRemoval=true on Feature.passives (and each of Passive's three
        // Effect lists beneath it) cascades this delete all the way down.
        feature.getPassives().remove(passiveOptional.get());
        featureRepository.save(feature);

        return null;
    }

    public ResponseEntity<?> addEffect(FeatureRoot root, Long featureId, Long passiveId, EffectRequestDTO request) {
        Optional<Feature> featureOptional = findInTree(root, featureId);
        if (featureOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Feature feature = featureOptional.get();
        Optional<Passive> passiveOptional = findPassiveInFeature(feature, passiveId);
        if (passiveOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Passive passive = passiveOptional.get();

        ResponseEntity<?> error = actionPassiveRules.addEffect(passive, request, root.getCampaignId());
        if (error != null) {
            return error;
        }

        return null;
    }

    public ResponseEntity<?> editEffect(FeatureRoot root, Long featureId, Long passiveId, EffectType effectType,
                                         Long effectId, EffectRequestDTO request) {
        Optional<Feature> featureOptional = findInTree(root, featureId);
        if (featureOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Feature feature = featureOptional.get();
        Optional<Passive> passiveOptional = findPassiveInFeature(feature, passiveId);
        if (passiveOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Passive passive = passiveOptional.get();

        ResponseEntity<?> error = actionPassiveRules.editEffect(passive, effectType, effectId, request, root.getCampaignId());
        if (error != null) {
            return error;
        }

        return null;
    }

    public ResponseEntity<?> removeEffect(FeatureRoot root, Long featureId, Long passiveId, EffectType effectType, Long effectId) {
        Optional<Feature> featureOptional = findInTree(root, featureId);
        if (featureOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Feature feature = featureOptional.get();
        Optional<Passive> passiveOptional = findPassiveInFeature(feature, passiveId);
        if (passiveOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Passive passive = passiveOptional.get();

        ResponseEntity<?> error = actionPassiveRules.removeEffect(passive, effectType, effectId);
        if (error != null) {
            return error;
        }
        passiveRepository.save(passive);

        return null;
    }

    private Optional<Passive> findPassiveInFeature(Feature feature, Long passiveId) {
        return feature.getPassives().stream()
                .filter(p -> p.getId().equals(passiveId))
                .findFirst();
    }

    public ResponseEntity<?> validateFeatureRequest(FeatureRequestDTO request) {
        if (request.getLevel() == null || request.getLevel() < 1) {
            return badRequest("level must be a positive integer");
        }
        if (request.getDescription() == null || request.getDescription().isBlank()) {
            return badRequest("description is required");
        }
        if (request.getName() == null || request.getName().isBlank()) {
            return badRequest("name is required");
        }
        if (request.getName().trim().length() > 120) {
            return badRequest("name must be at most 120 characters");
        }
        if (request.getMaxUses() != null && request.getRegainAt() == null) {
            return badRequest("regainAt is required when maxUses is set");
        }
        if (request.getMaxUses() == null && request.getRegainAt() != null) {
            return badRequest("maxUses is required when regainAt is set");
        }
        if (request.getMaxUses() != null && request.getMaxUses() < 1) {
            return badRequest("maxUses must be a positive integer");
        }
        return null;
    }

    private ResponseEntity<?> badRequest(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }
}
