package org.wolvitor.Classes.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.CharacterSheet.repos.CharacterClassEntryRepository;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.repos.ActionRepository;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.FeatureRepository;
import org.wolvitor.Classes.repos.PassiveRepository;
import org.wolvitor.Spells.repos.SpellListRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.utils.CampaignAuthUtils;
import org.wolvitor.dtos.Classes.ActionDTO;
import org.wolvitor.dtos.Classes.ClassDTO;
import org.wolvitor.dtos.Classes.ClassRequestDTO;
import org.wolvitor.dtos.Classes.ActionRequestDTO;
import org.wolvitor.dtos.Classes.EffectRequestDTO;
import org.wolvitor.dtos.Classes.FeatureDTO;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Classes.PassiveDTO;
import org.wolvitor.dtos.Classes.PassiveRequestDTO;
import org.wolvitor.dtos.Classes.UpdateClassRequestDTO;
import org.wolvitor.enums.EffectType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ClassManagementService {

    private final CharacterClassRepository characterClassRepository;
    private final FeatureRepository featureRepository;
    private final ActionRepository actionRepository;
    private final CampaignRepository campaignRepository;
    // Cross-module read-only dependency on Spells, purely so deleteClass can
    // answer 409 instead of letting the spell_list_homebrew_classes FK throw.
    // SpellList already depends on CharacterClass in the other direction and
    // both live in musicsync-server, so there's no build-level cycle.
    private final SpellListRepository spellListRepository;
    private final PassiveRepository passiveRepository;
    // Cross-module dependency on CharacterSheet, used only to back-link a
    // character's unlinked class entry when the campaign class it was
    // parsed against gets created after the character was imported. Same
    // direction as the SpellListRepository dependency above.
    private final CharacterClassEntryRepository characterClassEntryRepository;
    // Owner-independent Action/Passive/Effect validation and building
    // (MUSYNC-221), shared with ItemAbilityService.
    private final ActionPassiveRules actionPassiveRules;

    public ResponseEntity<?> listClasses(Long campaignId, Long userId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can access DM-Space");
        }

        List<ClassDTO> dtos = characterClassRepository.findByCampaignId(campaignId).stream()
                .map(this::toDto)
                .toList();
        return ResponseEntity.ok(dtos);
    }

    public ResponseEntity<?> getClass(Long campaignId, Long userId, Long classId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can access DM-Space");
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(toDto(classOptional.get()));
    }

    // @Transactional (BE-3): this method now performs multiple writes -- the
    // class save, plus one save per unlinked entry the back-link repair
    // finds. Before BE-3 this was a single write. If a back-link save fails
    // partway through, the class must not stay committed: there's no repair
    // endpoint, rename deliberately doesn't re-run this repair, and retrying
    // the POST would 409 on the now-existing class. One transaction makes
    // that retry clean again.
    @Transactional
    public ResponseEntity<?> createClass(Long campaignId, Long userId, ClassRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can create classes");
        }
        if (request.getName() == null || request.getName().isBlank()) {
            return badRequest("name is required");
        }
        if (characterClassRepository.existsByCampaignIdAndNameIgnoreCase(campaignId, request.getName())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "a class named '" + request.getName() + "' already exists in this campaign"));
        }

        CharacterClass entity = new CharacterClass(null, campaignId, request.getName(), new ArrayList<>());
        CharacterClass saved = characterClassRepository.save(entity);

        // Repair links for characters imported before this class existed:
        // any unlinked entry in this campaign whose parsed name matches is
        // back-filled now that the class it was waiting for exists.
        characterClassEntryRepository
                .findByCampaignClassIsNullAndNameIgnoreCaseAndCharacter_CampaignId(request.getName(), campaignId)
                .forEach(unlinkedEntry -> {
                    unlinkedEntry.setCampaignClass(saved);
                    characterClassEntryRepository.save(unlinkedEntry);
                });

        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(saved));
    }

    // Named updateClass, not renameClass: this now also sets
    // casterProgression, not just name.
    public ResponseEntity<?> updateClass(Long campaignId, Long userId, Long classId, UpdateClassRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can update classes");
        }
        if (request.getName() == null || request.getName().isBlank()) {
            return badRequest("name is required");
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!classOptional.get().getName().equalsIgnoreCase(request.getName())
                && characterClassRepository.existsByCampaignIdAndNameIgnoreCase(campaignId, request.getName())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "a class named '" + request.getName() + "' already exists in this campaign"));
        }

        // Deliberately does NOT re-run the back-link repair that createClass
        // does: a rename would have to both acquire newly-matching unlinked
        // entries and release entries that no longer match, and releasing
        // would silently strip a character's abilities. That's an accepted
        // edge, not an oversight.
        CharacterClass entity = classOptional.get();
        entity.setName(request.getName());
        // Partial-update semantics for this one field, not full-replace:
        // null means "leave unchanged," not "clear it." This route has a
        // pre-existing caller -- the frontend's rename flow (ClassList.tsx
        // -> useClassesData.renameClass -> classesService.renameClass) --
        // that sends a PUT body containing only {name}. If null here meant
        // "clear it," every rename through that path would silently wipe
        // casterProgression and drop every spell slot for characters of
        // that class, with no error and no visible signal to the DM. There
        // is deliberately no way to set the field back to null through this
        // API: null means "nobody has decided yet," a state a class enters
        // once at creation and never needs to return to -- NONE is the
        // explicit, honest value for "this class does not cast."
        if (request.getCasterProgression() != null) {
            entity.setCasterProgression(request.getCasterProgression());
        }
        CharacterClass saved = characterClassRepository.save(entity);
        return ResponseEntity.ok(toDto(saved));
    }

    public ResponseEntity<?> deleteClass(Long campaignId, Long userId, Long classId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can delete classes");
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        // A class still attached to a SpellList can't be deleted without
        // violating the join table's FK -- 409 rather than silently editing
        // the DM's spell lists out from under them.
        if (spellListRepository.existsByHomebrewClasses_Id(classOptional.get().getId())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "this class is still referenced by one or more spell lists; remove it from those lists first"));
        }
        // orphanRemoval=true on CharacterClass.features (and Feature.actions,
        // Action.damages) cascades this delete all the way down.
        characterClassRepository.delete(classOptional.get());
        return ResponseEntity.ok().build();
    }

    public ResponseEntity<?> addFeature(Long campaignId, Long userId, Long classId, FeatureRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can add features");
        }
        ResponseEntity<?> validation = validateFeatureRequest(request);
        if (validation != null) {
            return validation;
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CharacterClass characterClass = classOptional.get();

        Feature feature = new Feature(null, characterClass, request.getLevel(), request.getDescription(),
                request.getMaxUses(), request.getRegainAt(), new ArrayList<>(), new ArrayList<>());
        feature.setName(request.getName().trim());
        Feature saved = featureRepository.save(feature);
        characterClass.getFeatures().add(saved);

        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(characterClass));
    }

    public ResponseEntity<?> editFeature(Long campaignId, Long userId, Long classId, Long featureId, FeatureRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can edit features");
        }
        ResponseEntity<?> validation = validateFeatureRequest(request);
        if (validation != null) {
            return validation;
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CharacterClass characterClass = classOptional.get();
        Optional<Feature> featureOptional = findFeatureInClass(characterClass, featureId);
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

        return ResponseEntity.ok(toDto(characterClass));
    }

    public ResponseEntity<?> removeFeature(Long campaignId, Long userId, Long classId, Long featureId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can remove features");
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CharacterClass characterClass = classOptional.get();
        Optional<Feature> featureOptional = findFeatureInClass(characterClass, featureId);
        if (featureOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        // orphanRemoval=true on CharacterClass.features deletes the row (and,
        // via Feature.actions' own orphanRemoval, every Action/Damage beneath
        // it) once it's removed from this collection and the class is saved.
        characterClass.getFeatures().remove(featureOptional.get());
        characterClassRepository.save(characterClass);

        return ResponseEntity.ok(toDto(characterClass));
    }

    public ResponseEntity<?> addAction(Long campaignId, Long userId, Long classId, Long featureId, ActionRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can add actions");
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CharacterClass characterClass = classOptional.get();
        Optional<Feature> featureOptional = findFeatureInClass(characterClass, featureId);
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

        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(characterClass));
    }

    public ResponseEntity<?> editAction(Long campaignId, Long userId, Long classId, Long featureId, Long actionId, ActionRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can edit actions");
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CharacterClass characterClass = classOptional.get();
        Optional<Feature> featureOptional = findFeatureInClass(characterClass, featureId);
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

        return ResponseEntity.ok(toDto(characterClass));
    }

    public ResponseEntity<?> removeAction(Long campaignId, Long userId, Long classId, Long featureId, Long actionId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can remove actions");
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CharacterClass characterClass = classOptional.get();
        Optional<Feature> featureOptional = findFeatureInClass(characterClass, featureId);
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

        return ResponseEntity.ok(toDto(characterClass));
    }

    public ResponseEntity<?> addPassive(Long campaignId, Long userId, Long classId, Long featureId, PassiveRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can add passives");
        }
        if (Boolean.TRUE.equals(request.getRequiresAttunement())) {
            return badRequest("requiresAttunement is only allowed on item passives");
        }
        ResponseEntity<?> validation = actionPassiveRules.validatePassiveRequest(request);
        if (validation != null) {
            return validation;
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CharacterClass characterClass = classOptional.get();
        Optional<Feature> featureOptional = findFeatureInClass(characterClass, featureId);
        if (featureOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Feature feature = featureOptional.get();

        Passive passive = new Passive(null, feature, request.getName(), request.getDescription(),
                new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        Passive saved = passiveRepository.save(passive);
        feature.getPassives().add(saved);

        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(characterClass));
    }

    public ResponseEntity<?> editPassive(Long campaignId, Long userId, Long classId, Long featureId, Long passiveId, PassiveRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can edit passives");
        }
        if (Boolean.TRUE.equals(request.getRequiresAttunement())) {
            return badRequest("requiresAttunement is only allowed on item passives");
        }
        ResponseEntity<?> validation = actionPassiveRules.validatePassiveRequest(request);
        if (validation != null) {
            return validation;
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CharacterClass characterClass = classOptional.get();
        Optional<Feature> featureOptional = findFeatureInClass(characterClass, featureId);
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

        return ResponseEntity.ok(toDto(characterClass));
    }

    public ResponseEntity<?> removePassive(Long campaignId, Long userId, Long classId, Long featureId, Long passiveId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can remove passives");
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CharacterClass characterClass = classOptional.get();
        Optional<Feature> featureOptional = findFeatureInClass(characterClass, featureId);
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

        return ResponseEntity.ok(toDto(characterClass));
    }

    public ResponseEntity<?> addEffect(Long campaignId, Long userId, Long classId, Long featureId, Long passiveId, EffectRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can add effects");
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CharacterClass characterClass = classOptional.get();
        Optional<Feature> featureOptional = findFeatureInClass(characterClass, featureId);
        if (featureOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Feature feature = featureOptional.get();
        Optional<Passive> passiveOptional = findPassiveInFeature(feature, passiveId);
        if (passiveOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Passive passive = passiveOptional.get();

        ResponseEntity<?> error = actionPassiveRules.addEffect(passive, request, characterClass.getCampaignId());
        if (error != null) {
            return error;
        }

        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(characterClass));
    }

    public ResponseEntity<?> editEffect(Long campaignId, Long userId, Long classId, Long featureId, Long passiveId,
                                         String effectTypeRaw, Long effectId, EffectRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can edit effects");
        }

        Object effectTypeOrError = actionPassiveRules.resolveEffectType(effectTypeRaw);
        if (effectTypeOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        EffectType effectType = (EffectType) effectTypeOrError;
        if (request.getEffectType() != effectType) {
            return badRequest("effectType in the URL must match effectType in the request body");
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CharacterClass characterClass = classOptional.get();
        Optional<Feature> featureOptional = findFeatureInClass(characterClass, featureId);
        if (featureOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Feature feature = featureOptional.get();
        Optional<Passive> passiveOptional = findPassiveInFeature(feature, passiveId);
        if (passiveOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Passive passive = passiveOptional.get();

        ResponseEntity<?> error = actionPassiveRules.editEffect(passive, effectType, effectId, request, characterClass.getCampaignId());
        if (error != null) {
            return error;
        }

        return ResponseEntity.ok(toDto(characterClass));
    }

    public ResponseEntity<?> removeEffect(Long campaignId, Long userId, Long classId, Long featureId, Long passiveId,
                                           String effectTypeRaw, Long effectId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can remove effects");
        }

        Object effectTypeOrError = actionPassiveRules.resolveEffectType(effectTypeRaw);
        if (effectTypeOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        EffectType effectType = (EffectType) effectTypeOrError;

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CharacterClass characterClass = classOptional.get();
        Optional<Feature> featureOptional = findFeatureInClass(characterClass, featureId);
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

        return ResponseEntity.ok(toDto(characterClass));
    }

    private Optional<Feature> findFeatureInClass(CharacterClass characterClass, Long featureId) {
        return characterClass.getFeatures().stream()
                .filter(f -> f.getId().equals(featureId))
                .findFirst();
    }

    private Optional<Passive> findPassiveInFeature(Feature feature, Long passiveId) {
        return feature.getPassives().stream()
                .filter(p -> p.getId().equals(passiveId))
                .findFirst();
    }

    private ResponseEntity<?> validateFeatureRequest(FeatureRequestDTO request) {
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

    Optional<CharacterClass> findInCampaign(Long campaignId, Long classId) {
        return characterClassRepository.findById(classId)
                .filter(c -> c.getCampaignId().equals(campaignId));
    }

    ClassDTO toDto(CharacterClass entity) {
        List<FeatureDTO> features = entity.getFeatures() == null ? List.of() : entity.getFeatures().stream()
                .map(this::toDto)
                .toList();
        ClassDTO dto = new ClassDTO(entity.getId(), entity.getCampaignId(), entity.getName(), features);
        // Passed through as-is, including null -- null means the DM never
        // set it, and CasterProgressionResolver (not this mapping) is what
        // treats that as NONE. Coercing it here would throw away the
        // "never set" vs "explicitly NONE" distinction before it ever
        // reaches a caller.
        dto.setCasterProgression(entity.getCasterProgression());
        return dto;
    }

    FeatureDTO toDto(Feature entity) {
        List<ActionDTO> actions = entity.getActions() == null ? List.of() : entity.getActions().stream()
                .map(AbilityDtoMapper::toDto)
                .toList();
        List<PassiveDTO> passives = entity.getPassives() == null ? List.of() : entity.getPassives().stream()
                .map(AbilityDtoMapper::toDto)
                .toList();
        FeatureDTO dto = new FeatureDTO(entity.getId(), entity.getLevel(), entity.getDescription(),
                entity.getMaxUses(), entity.getRegainAt(), actions, passives);
        dto.setName(entity.getName());
        return dto;
    }

    private ResponseEntity<?> badRequest(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }

    private ResponseEntity<?> forbidden(String message) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", message));
    }
}
