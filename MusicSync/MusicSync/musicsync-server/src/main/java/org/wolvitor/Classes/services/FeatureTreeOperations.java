package org.wolvitor.Classes.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.entities.FeatureRoot;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.repos.ActionRepository;
import org.wolvitor.Classes.repos.FeatureRepository;
import org.wolvitor.Classes.repos.PassiveRepository;
import org.wolvitor.dtos.Classes.ActionRequestDTO;
import org.wolvitor.dtos.Classes.EffectRequestDTO;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Classes.OptionRequestDTO;
import org.wolvitor.dtos.Classes.PassiveRequestDTO;
import org.wolvitor.dtos.Classes.PickCountRowDTO;
import org.wolvitor.enums.EffectType;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// The post-lookup half of every feature/action/passive/effect mutation on a
// FeatureRoot (CharacterClass or Subclass), shared by ClassManagementService
// and (Task 5) the subclass service. Pre-lookup checks (campaign 404, DM
// 403, class lookup, and the field validations the ordering rule pins to
// running before the feature lookup) stay with the caller; each method here
// returns null on success or the error ResponseEntity to send as-is. Moved
// from ClassManagementService (Task 2); the feature-kind, option and
// pick-count rules (Subclasses D1-D5, A4-A6) were added in Task 3, the
// subclass level rules (D6, D7, D13) in Task 5.
@Component
@RequiredArgsConstructor
public class FeatureTreeOperations {

    private final FeatureRepository featureRepository;
    private final ActionRepository actionRepository;
    private final PassiveRepository passiveRepository;
    private final ActionPassiveRules actionPassiveRules;
    private final SubclassCatalog catalog;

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
        // A5: options are created only through addOption, under their CHOICE.
        if (request.getKind() == FeatureKind.OPTION) {
            return badRequest("options are created under a choice feature");
        }
        if (request.getKind() == FeatureKind.SUBCLASS_SELECTION) {
            // Subclasses D7, species D7: only a class has one.
            if (root instanceof Subclass) {
                return badRequest("a subclass can't have a Subclass Selection feature");
            }
            if (!(root instanceof CharacterClass)) {
                return badRequest("a species can't have a Subclass Selection feature");
            }
            // D5: one per class.
            boolean hasOne = root.getFeatures().stream()
                    .anyMatch(f -> f.getKind() == FeatureKind.SUBCLASS_SELECTION);
            if (hasOne) {
                return badRequest("this class already has a Subclass Selection feature");
            }
            if (root instanceof CharacterClass cls) {
                ResponseEntity<?> aboveSubclassFeature = selectionAboveSubclassFeature(cls, request.getLevel());
                if (aboveSubclassFeature != null) {
                    return aboveSubclassFeature;
                }
            }
        }
        if (root instanceof Subclass subclass) {
            ResponseEntity<?> belowSelection = belowSelectionLevel(subclass, request.getLevel());
            if (belowSelection != null) {
                return belowSelection;
            }
        }

        Feature feature = new Feature(null, null, request.getLevel(), request.getDescription(),
                request.getMaxUses(), request.getRegainAt(), new ArrayList<>(), new ArrayList<>());
        feature.setName(request.getName().trim());
        feature.setKind(request.getKind());
        if (request.getKind() == FeatureKind.CHOICE) {
            // Feats V31: every CHOICE has a Selection type. Task 3 lets a
            // feat's request choose it; until then it is always OPTIONS.
            feature.setSelectionType(SelectionType.OPTIONS);
            // Saved by the feature's cascade.
            addPickCounts(feature, request.getPickCounts());
        }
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
        if (request.getKind() != feature.getKind()) {
            return badRequest("kind can't change; delete the feature and create a new one");
        }
        if (root instanceof Subclass subclass && feature.getKind() != FeatureKind.OPTION) {
            ResponseEntity<?> belowSelection = belowSelectionLevel(subclass, request.getLevel());
            if (belowSelection != null) {
                return belowSelection;
            }
        }
        if (root instanceof CharacterClass cls && feature.getKind() == FeatureKind.SUBCLASS_SELECTION) {
            ResponseEntity<?> aboveSubclassFeature = selectionAboveSubclassFeature(cls, request.getLevel());
            if (aboveSubclassFeature != null) {
                return aboveSubclassFeature;
            }
        }
        feature.setDescription(request.getDescription());
        feature.setName(request.getName().trim());
        feature.setMaxUses(request.getMaxUses());
        feature.setRegainAt(request.getRegainAt());
        // An OPTION's level always follows its CHOICE parent's; the
        // request's level is ignored for it.
        if (feature.getKind() != FeatureKind.OPTION) {
            feature.setLevel(request.getLevel());
        }
        if (feature.getKind() == FeatureKind.CHOICE) {
            replacePickCounts(feature, request.getPickCounts());
            for (Feature option : feature.getOptions()) {
                option.setLevel(request.getLevel());
            }
        }
        featureRepository.save(feature);

        return null;
    }

    public ResponseEntity<?> addOption(FeatureRoot root, Long choiceId, OptionRequestDTO request) {
        if (request == null || request.getName() == null || request.getName().isBlank()) {
            return badRequest("name is required");
        }
        if (request.getName().trim().length() > 120) {
            return badRequest("name must be at most 120 characters");
        }
        if (request.getDescription() == null || request.getDescription().isBlank()) {
            return badRequest("description is required");
        }
        ResponseEntity<?> uses = validateUses(request.getMaxUses(), request.getRegainAt());
        if (uses != null) {
            return uses;
        }
        Optional<Feature> parentOptional = findInTree(root, choiceId);
        if (parentOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Feature parent = parentOptional.get();
        if (parent.getKind() != FeatureKind.CHOICE) {
            return badRequest("options can only be added to a choice feature");
        }
        Feature option = new Feature(null, null, parent.getLevel(), request.getDescription(),
                request.getMaxUses(), request.getRegainAt(), new ArrayList<>(), new ArrayList<>());
        option.setName(request.getName().trim());
        option.setKind(FeatureKind.OPTION);
        option.setParentFeature(parent);
        Feature saved = featureRepository.save(option);
        parent.getOptions().add(saved);
        return null;
    }

    // The rows passed validatePickCounts, so they are already in level order.
    private static void addPickCounts(Feature feature, List<PickCountRowDTO> rows) {
        for (PickCountRowDTO row : rows) {
            feature.getPickCounts().add(new FeaturePickCount(null, feature, row.getLevel(), row.getPicks()));
        }
    }

    // Makes the step table equal the request's rows while keeping the row
    // at every level that stays (only its picks change). Clearing and
    // re-adding everything would insert the new rows (on save, IDENTITY ids)
    // before Hibernate deletes the orphaned old ones, and a level present in
    // both would trip the (feature_id, level) unique key
    // (FeatureKindsFlushTest). A new row's level is never held by an old row,
    // so its early insert can't collide.
    private static void replacePickCounts(Feature feature, List<PickCountRowDTO> rows) {
        Map<Integer, FeaturePickCount> byLevel = new HashMap<>();
        for (FeaturePickCount existing : feature.getPickCounts()) {
            byLevel.put(existing.getLevel(), existing);
        }
        List<FeaturePickCount> replaced = new ArrayList<>();
        for (PickCountRowDTO row : rows) {
            FeaturePickCount kept = byLevel.get(row.getLevel());
            if (kept == null) {
                replaced.add(new FeaturePickCount(null, feature, row.getLevel(), row.getPicks()));
            } else {
                kept.setPicks(row.getPicks());
                replaced.add(kept);
            }
        }
        feature.getPickCounts().clear();
        feature.getPickCounts().addAll(replaced);
    }

    @Transactional
    public ResponseEntity<?> removeFeature(FeatureRoot root, Long featureId) {
        Optional<Feature> featureOptional = findInTree(root, featureId);
        if (featureOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Feature feature = featureOptional.get();
        // D13: the selection gates the class's own subclasses.
        if (root instanceof CharacterClass cls && feature.getKind() == FeatureKind.SUBCLASS_SELECTION
                && catalog.hasOwnSubclasses(cls)) {
            return conflict("this class has subclasses; delete them before removing its Subclass Selection");
        }
        // D9: without a selection a replacing class inherits nothing, so an
        // entry linked to one of the global class's subclasses would be
        // stranded.
        if (root instanceof CharacterClass cls && feature.getKind() == FeatureKind.SUBCLASS_SELECTION
                && !cls.isGlobal() && cls.getReplacesClass() != null) {
            Optional<ResponseEntity<?>> problem = catalog.effectiveSetChangeProblem(cls, cls.getReplacesClass(), null);
            if (problem.isPresent()) {
                return problem.get();
            }
        }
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
        if (feature.getKind() == FeatureKind.CHOICE || feature.getKind() == FeatureKind.SUBCLASS_SELECTION) {
            return badRequest("only granted features and options can have actions");
        }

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
        if (feature.getKind() == FeatureKind.CHOICE || feature.getKind() == FeatureKind.SUBCLASS_SELECTION) {
            return badRequest("only granted features and options can have passives");
        }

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
        if (request.getKind() == null) {
            return badRequest("kind is required");
        }
        boolean option = request.getKind() == FeatureKind.OPTION;
        if (!option && (request.getLevel() == null || request.getLevel() < 1)) {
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
        ResponseEntity<?> uses = validateUses(request.getMaxUses(), request.getRegainAt());
        if (uses != null) {
            return uses;
        }
        if ((request.getKind() == FeatureKind.CHOICE || request.getKind() == FeatureKind.SUBCLASS_SELECTION)
                && (request.getMaxUses() != null || request.getRegainAt() != null)) {
            return badRequest("a choice or subclass selection feature has no uses of its own");
        }
        // A6: for every kind but CHOICE this only rejects non-empty rows --
        // an OPTION edit included.
        return validatePickCounts(request.getKind(), request.getLevel(), request.getPickCounts());
    }

    private ResponseEntity<?> validateUses(Integer maxUses, RegainAt regainAt) {
        if (maxUses != null && regainAt == null) {
            return badRequest("regainAt is required when maxUses is set");
        }
        if (maxUses == null && regainAt != null) {
            return badRequest("maxUses is required when regainAt is set");
        }
        if (maxUses != null && maxUses < 1) {
            return badRequest("maxUses must be a positive integer");
        }
        return null;
    }

    // D4 as A6: the step table of a CHOICE feature.
    private ResponseEntity<?> validatePickCounts(FeatureKind kind, Integer featureLevel, List<PickCountRowDTO> rows) {
        boolean empty = rows == null || rows.isEmpty();
        if (kind != FeatureKind.CHOICE) {
            return empty ? null : badRequest("pickCounts are only allowed on a choice feature");
        }
        if (empty) {
            return badRequest("a choice feature needs pickCounts");
        }
        Integer previousLevel = null;
        Integer previousPicks = null;
        for (PickCountRowDTO row : rows) {
            if (row == null || row.getLevel() == null || row.getPicks() == null) {
                return badRequest("every pickCounts row needs a level and picks");
            }
            if (row.getLevel() < 1 || row.getLevel() > 20) {
                return badRequest("pickCounts levels must be between 1 and 20");
            }
            if (row.getPicks() < 1) {
                return badRequest("picks must be at least 1");
            }
            if (previousLevel == null && !row.getLevel().equals(featureLevel)) {
                return badRequest("the first pickCounts row must be at the feature's level (" + featureLevel + ")");
            }
            if (previousLevel != null && row.getLevel() <= previousLevel) {
                return badRequest("pickCounts levels must be strictly increasing");
            }
            if (previousPicks != null && row.getPicks() < previousPicks) {
                return badRequest("picks can't decrease at a higher level");
            }
            previousLevel = row.getLevel();
            previousPicks = row.getPicks();
        }
        return null;
    }

    // D6: a subclass's own features start at its Subclass Selection level.
    // The level is non-null here: validateFeatureRequest rejects a null
    // level for every non-OPTION kind before any lookup.
    private ResponseEntity<?> belowSelectionLevel(Subclass subclass, Integer level) {
        int minimum = catalog.minimumFeatureLevel(subclass);
        if (level < minimum) {
            return badRequest("subclass features start at level " + minimum + " (the Subclass Selection level)");
        }
        return null;
    }

    // D13: the Subclass Selection can't sit above a feature of a subclass it
    // gates -- that feature would be reachable before the subclass is picked.
    private ResponseEntity<?> selectionAboveSubclassFeature(CharacterClass cls, Integer level) {
        Optional<Integer> lowest = catalog.lowestSubclassFeatureLevel(cls);
        if (lowest.isPresent() && lowest.get() < level) {
            return conflict("the Subclass Selection can't be above level " + lowest.get()
                    + ": a subclass feature starts there");
        }
        return null;
    }

    private ResponseEntity<?> badRequest(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }

    private ResponseEntity<?> conflict(String message) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", message));
    }
}
