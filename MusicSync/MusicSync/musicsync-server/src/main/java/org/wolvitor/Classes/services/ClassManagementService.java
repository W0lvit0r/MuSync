package org.wolvitor.Classes.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.ConditionEffect;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.ModificationEffect;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.SpellEffect;
import org.wolvitor.Classes.repos.ActionRepository;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.ConditionEffectRepository;
import org.wolvitor.Classes.repos.FeatureRepository;
import org.wolvitor.Classes.repos.ModificationEffectRepository;
import org.wolvitor.Classes.repos.PassiveRepository;
import org.wolvitor.Classes.repos.SpellEffectRepository;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.repos.SpellListRepository;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.utils.CampaignAuthUtils;
import org.wolvitor.dtos.Classes.ActionDTO;
import org.wolvitor.dtos.Classes.ClassDTO;
import org.wolvitor.dtos.Classes.ClassRequestDTO;
import org.wolvitor.dtos.Classes.ActionRequestDTO;
import org.wolvitor.dtos.Classes.ConditionEffectDTO;
import org.wolvitor.dtos.Classes.ConditionEffectRequestDTO;
import org.wolvitor.dtos.Classes.DamageDTO;
import org.wolvitor.dtos.Classes.DamageRequestDTO;
import org.wolvitor.dtos.Classes.EffectDTO;
import org.wolvitor.dtos.Classes.EffectRequestDTO;
import org.wolvitor.dtos.Classes.FeatureDTO;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Classes.ModificationEffectDTO;
import org.wolvitor.dtos.Classes.ModificationEffectRequestDTO;
import org.wolvitor.dtos.Classes.PassiveDTO;
import org.wolvitor.dtos.Classes.PassiveRequestDTO;
import org.wolvitor.dtos.Classes.SpellEffectDTO;
import org.wolvitor.dtos.Classes.SpellEffectRequestDTO;
import org.wolvitor.enums.EffectType;
import org.wolvitor.enums.ModificationTargetType;
import org.wolvitor.enums.SpellAccessType;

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
    private final ModificationEffectRepository modificationEffectRepository;
    private final ConditionEffectRepository conditionEffectRepository;
    private final SpellEffectRepository spellEffectRepository;
    // Cross-module read-only dependency on CharacterSheet, for validating a
    // ModificationEffect's skillDefinitionId (SKILL target) -- same
    // cross-module-but-same-Maven-module shape as spellListRepository above.
    private final SkillDefinitionRepository skillDefinitionRepository;
    // Cross-module read-only dependency on Spells, for validating and
    // resolving a SpellEffect's spellId -- same predicate as
    // SpellListManagementService.setSpells (global-or-same-campaign-homebrew).
    private final SpellRepository spellRepository;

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
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(saved));
    }

    public ResponseEntity<?> renameClass(Long campaignId, Long userId, Long classId, ClassRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can rename classes");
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

        CharacterClass entity = classOptional.get();
        entity.setName(request.getName());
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

        ResponseEntity<?> fieldValidation = validateActionRequest(request);
        if (fieldValidation != null) {
            return fieldValidation;
        }
        Object parentOrError = resolveParent(feature, request.getParentActionId(), null);
        if (parentOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        Action parent = (Action) parentOrError;

        boolean isAttack = Boolean.TRUE.equals(request.getAttack());
        Action action = new Action(null, feature, request.getActionType(), isAttack, request.getDescription(), parent,
                request.getMainAbility(), request.getRange(), request.getDurationAmount(), request.getDurationUnit(), new ArrayList<>());
        if (isAttack) {
            action.setDamages(buildDamages(request.getDamages(), action));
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

        ResponseEntity<?> fieldValidation = validateActionRequest(request);
        if (fieldValidation != null) {
            return fieldValidation;
        }
        boolean isAttack = Boolean.TRUE.equals(request.getAttack());
        boolean hasChildren = actionRepository.existsByParentAction_Id(actionId);
        if (isAttack && hasChildren) {
            return badRequest("an action with existing sub-actions cannot be marked as an attack");
        }
        // An action that already has its own children can't become someone
        // else's child either -- that would create a 2-level-deep chain,
        // violating "max 1 level deep" just as surely as chaining the other
        // direction (checked in resolveParent via the *candidate parent's*
        // own parentAction).
        if (request.getParentActionId() != null && hasChildren) {
            return badRequest("an action with existing sub-actions cannot itself become a sub-action");
        }
        Object parentOrError = resolveParent(feature, request.getParentActionId(), actionId);
        if (parentOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        Action parent = (Action) parentOrError;

        action.setActionType(request.getActionType());
        action.setAttack(isAttack);
        action.setDescription(request.getDescription());
        action.setParentAction(parent);
        action.setMainAbility(isAttack ? request.getMainAbility() : null);
        action.setRange(isAttack ? request.getRange() : null);
        action.setDurationAmount(isAttack ? request.getDurationAmount() : null);
        action.setDurationUnit(isAttack ? request.getDurationUnit() : null);
        action.getDamages().clear();
        if (isAttack) {
            action.getDamages().addAll(buildDamages(request.getDamages(), action));
        }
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
        ResponseEntity<?> validation = validatePassiveRequest(request);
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
        ResponseEntity<?> validation = validatePassiveRequest(request);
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

        if (request instanceof ModificationEffectRequestDTO modRequest) {
            Object effectOrError = buildModificationEffect(modRequest, passive);
            if (effectOrError instanceof ResponseEntity<?> error) {
                return error;
            }
            ModificationEffect saved = modificationEffectRepository.save((ModificationEffect) effectOrError);
            passive.getModificationEffects().add(saved);
        } else if (request instanceof ConditionEffectRequestDTO condRequest) {
            ResponseEntity<?> validation = validateConditionEffectRequest(condRequest);
            if (validation != null) {
                return validation;
            }
            ConditionEffect effect = new ConditionEffect();
            effect.setPassive(passive);
            effect.setCondition(condRequest.getCondition());
            effect.setMode(condRequest.getMode());
            ConditionEffect saved = conditionEffectRepository.save(effect);
            passive.getConditionEffects().add(saved);
        } else if (request instanceof SpellEffectRequestDTO spellRequest) {
            Object spellOrError = resolveSpellEffectSpell(spellRequest, characterClass.getCampaignId());
            if (spellOrError instanceof ResponseEntity<?> error) {
                return error;
            }
            SpellEffect effect = new SpellEffect();
            effect.setPassive(passive);
            effect.setSpell((Spell) spellOrError);
            effect.setAccessType(spellRequest.getAccessType());
            effect.setMaxUses(spellRequest.getMaxUses());
            effect.setRegainAt(spellRequest.getRegainAt());
            SpellEffect saved = spellEffectRepository.save(effect);
            passive.getSpellEffects().add(saved);
        } else {
            return badRequest("effectType is required");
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

        Object effectTypeOrError = resolveEffectType(effectTypeRaw);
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

        switch (effectType) {
            case MODIFICATION -> {
                Optional<ModificationEffect> existingOptional = passive.getModificationEffects().stream()
                        .filter(e -> e.getId().equals(effectId)).findFirst();
                if (existingOptional.isEmpty()) {
                    return ResponseEntity.notFound().build();
                }
                Object effectOrError = buildModificationEffect((ModificationEffectRequestDTO) request, passive);
                if (effectOrError instanceof ResponseEntity<?> error) {
                    return error;
                }
                ModificationEffect updated = (ModificationEffect) effectOrError;
                ModificationEffect existing = existingOptional.get();
                existing.setTargetType(updated.getTargetType());
                existing.setAdjustableValue(updated.getAdjustableValue());
                existing.setSkillDefinition(updated.getSkillDefinition());
                existing.setSavingThrowAbility(updated.getSavingThrowAbility());
                existing.setSpeedType(updated.getSpeedType());
                existing.setSenseType(updated.getSenseType());
                existing.setType(updated.getType());
                existing.setValueSource(updated.getValueSource());
                existing.setFlatValue(updated.getFlatValue());
                existing.setSourceAbility(updated.getSourceAbility());
                existing.setLabel(updated.getLabel());
                modificationEffectRepository.save(existing);
            }
            case CONDITION -> {
                Optional<ConditionEffect> existingOptional = passive.getConditionEffects().stream()
                        .filter(e -> e.getId().equals(effectId)).findFirst();
                if (existingOptional.isEmpty()) {
                    return ResponseEntity.notFound().build();
                }
                ConditionEffectRequestDTO condRequest = (ConditionEffectRequestDTO) request;
                ResponseEntity<?> validation = validateConditionEffectRequest(condRequest);
                if (validation != null) {
                    return validation;
                }
                ConditionEffect existing = existingOptional.get();
                existing.setCondition(condRequest.getCondition());
                existing.setMode(condRequest.getMode());
                conditionEffectRepository.save(existing);
            }
            case SPELL -> {
                Optional<SpellEffect> existingOptional = passive.getSpellEffects().stream()
                        .filter(e -> e.getId().equals(effectId)).findFirst();
                if (existingOptional.isEmpty()) {
                    return ResponseEntity.notFound().build();
                }
                SpellEffectRequestDTO spellRequest = (SpellEffectRequestDTO) request;
                Object spellOrError = resolveSpellEffectSpell(spellRequest, characterClass.getCampaignId());
                if (spellOrError instanceof ResponseEntity<?> error) {
                    return error;
                }
                SpellEffect existing = existingOptional.get();
                existing.setSpell((Spell) spellOrError);
                existing.setAccessType(spellRequest.getAccessType());
                existing.setMaxUses(spellRequest.getMaxUses());
                existing.setRegainAt(spellRequest.getRegainAt());
                spellEffectRepository.save(existing);
            }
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

        Object effectTypeOrError = resolveEffectType(effectTypeRaw);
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

        switch (effectType) {
            case MODIFICATION -> {
                Optional<ModificationEffect> existingOptional = passive.getModificationEffects().stream()
                        .filter(e -> e.getId().equals(effectId)).findFirst();
                if (existingOptional.isEmpty()) {
                    return ResponseEntity.notFound().build();
                }
                passive.getModificationEffects().remove(existingOptional.get());
            }
            case CONDITION -> {
                Optional<ConditionEffect> existingOptional = passive.getConditionEffects().stream()
                        .filter(e -> e.getId().equals(effectId)).findFirst();
                if (existingOptional.isEmpty()) {
                    return ResponseEntity.notFound().build();
                }
                passive.getConditionEffects().remove(existingOptional.get());
            }
            case SPELL -> {
                Optional<SpellEffect> existingOptional = passive.getSpellEffects().stream()
                        .filter(e -> e.getId().equals(effectId)).findFirst();
                if (existingOptional.isEmpty()) {
                    return ResponseEntity.notFound().build();
                }
                passive.getSpellEffects().remove(existingOptional.get());
            }
        }
        passiveRepository.save(passive);

        return ResponseEntity.ok(toDto(characterClass));
    }

    // Returns either the resolved parent Action (possibly null, meaning "no
    // parent") or a ResponseEntity error to return as-is. excludeActionId is
    // the action currently being edited (null when adding), so it can't be
    // set as its own parent.
    private Object resolveParent(Feature feature, Long parentActionId, Long excludeActionId) {
        if (parentActionId == null) {
            return null;
        }
        if (parentActionId.equals(excludeActionId)) {
            return badRequest("an action cannot be its own parent");
        }
        Optional<Action> parentOptional = actionRepository.findById(parentActionId);
        if (parentOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Action parent = parentOptional.get();
        if (!parent.getFeature().getId().equals(feature.getId())) {
            return badRequest("parentAction must belong to the same feature");
        }
        if (parent.getParentAction() != null) {
            return badRequest("parentAction cannot itself be a sub-action (max 1 level deep)");
        }
        if (parent.isAttack()) {
            return badRequest("parentAction cannot be an attack action");
        }
        return parent;
    }

    private List<Damage> buildDamages(List<DamageRequestDTO> requests, Action owner) {
        if (requests == null) {
            return new ArrayList<>();
        }
        List<Damage> damages = new ArrayList<>();
        for (DamageRequestDTO request : requests) {
            damages.add(new Damage(null, owner, request.getDie(), request.getAmount(), request.getBaseDamage(), request.getDamageType()));
        }
        return damages;
    }

    private ResponseEntity<?> validateActionRequest(ActionRequestDTO request) {
        if (request.getActionType() == null) {
            return badRequest("actionType is required");
        }
        if (request.getDescription() == null || request.getDescription().isBlank()) {
            return badRequest("description is required");
        }
        boolean isAttack = Boolean.TRUE.equals(request.getAttack());
        if (isAttack) {
            if (request.getMainAbility() == null) {
                return badRequest("mainAbility is required when isAttack is true");
            }
            if (request.getRange() == null || request.getRange() < 0) {
                return badRequest("range is required when isAttack is true");
            }
            if (request.getDurationAmount() == null || request.getDurationAmount() < 1) {
                return badRequest("durationAmount is required when isAttack is true");
            }
            if (request.getDurationUnit() == null) {
                return badRequest("durationUnit is required when isAttack is true");
            }
            List<DamageRequestDTO> damages = request.getDamages() == null ? List.of() : request.getDamages();
            if (damages.size() > 2) {
                return badRequest("an action can have at most two Damages");
            }
            for (DamageRequestDTO damage : damages) {
                if (damage.getDie() == null) {
                    return badRequest("die is required for every Damage");
                }
                if (damage.getAmount() == null || damage.getAmount() < 0) {
                    return badRequest("amount is required for every Damage");
                }
                if (damage.getDamageType() == null) {
                    return badRequest("damageType is required for every Damage");
                }
            }
        } else {
            if (request.getMainAbility() != null || request.getRange() != null
                    || request.getDurationAmount() != null || request.getDurationUnit() != null
                    || (request.getDamages() != null && !request.getDamages().isEmpty())) {
                return badRequest("attack-only fields (mainAbility, range, duration, damages) must be omitted when isAttack is false");
            }
        }
        return null;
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

    private ResponseEntity<?> validatePassiveRequest(PassiveRequestDTO request) {
        if (request.getName() == null || request.getName().isBlank()) {
            return badRequest("name is required");
        }
        if (request.getDescription() == null || request.getDescription().isBlank()) {
            return badRequest("description is required");
        }
        if (request.getEffects() != null && !request.getEffects().isEmpty()) {
            return badRequest("effects must be managed through the /effects routes, not embedded in the Passive body");
        }
        return null;
    }

    private ResponseEntity<?> validateModificationEffectRequest(ModificationEffectRequestDTO request) {
        if (request.getTargetType() == null) {
            return badRequest("targetType is required");
        }
        int slotsSet = countNonNull(request.getAdjustableValue(), request.getSkillDefinitionId(),
                request.getSavingThrowAbility(), request.getSpeedType(), request.getSenseType());
        if (slotsSet != 1) {
            return badRequest("exactly one of adjustableValue, skillDefinitionId, savingThrowAbility, speedType, senseType must be set");
        }
        boolean slotMatchesTarget = switch (request.getTargetType()) {
            case ADJUSTABLE_VALUE -> request.getAdjustableValue() != null;
            case SKILL -> request.getSkillDefinitionId() != null;
            case SAVING_THROW -> request.getSavingThrowAbility() != null;
            case SPEED -> request.getSpeedType() != null;
            case SENSE -> request.getSenseType() != null;
        };
        if (!slotMatchesTarget) {
            return badRequest("the set target-slot field must match targetType");
        }
        if (request.getType() == null) {
            return badRequest("type is required");
        }
        if (request.getValueSource() == null) {
            return badRequest("valueSource is required");
        }
        switch (request.getValueSource()) {
            case FLAT -> {
                if (request.getFlatValue() == null) {
                    return badRequest("flatValue is required when valueSource is FLAT");
                }
                if (request.getSourceAbility() != null) {
                    return badRequest("sourceAbility must be omitted when valueSource is FLAT");
                }
            }
            case ABILITY_MODIFIER -> {
                if (request.getSourceAbility() == null) {
                    return badRequest("sourceAbility is required when valueSource is ABILITY_MODIFIER");
                }
                if (request.getFlatValue() != null) {
                    return badRequest("flatValue must be omitted when valueSource is ABILITY_MODIFIER");
                }
            }
            case PROFICIENCY_BONUS -> {
                if (request.getFlatValue() != null || request.getSourceAbility() != null) {
                    return badRequest("flatValue and sourceAbility must be omitted when valueSource is PROFICIENCY_BONUS");
                }
            }
        }
        if (request.getLabel() == null || request.getLabel().isBlank()) {
            return badRequest("label is required");
        }
        return null;
    }

    private static int countNonNull(Object... values) {
        int count = 0;
        for (Object value : values) {
            if (value != null) {
                count++;
            }
        }
        return count;
    }

    // Validates and builds a ModificationEffect from a request, resolving
    // its skillDefinition FK when targetType == SKILL. Returns either the
    // built (unsaved) entity or a ResponseEntity error -- same Object-return
    // convention as resolveParent.
    private Object buildModificationEffect(ModificationEffectRequestDTO request, Passive passive) {
        ResponseEntity<?> validation = validateModificationEffectRequest(request);
        if (validation != null) {
            return validation;
        }
        ModificationEffect effect = new ModificationEffect();
        effect.setPassive(passive);
        effect.setTargetType(request.getTargetType());
        effect.setAdjustableValue(request.getAdjustableValue());
        effect.setSavingThrowAbility(request.getSavingThrowAbility());
        effect.setSpeedType(request.getSpeedType());
        effect.setSenseType(request.getSenseType());
        effect.setType(request.getType());
        effect.setValueSource(request.getValueSource());
        effect.setFlatValue(request.getFlatValue());
        effect.setSourceAbility(request.getSourceAbility());
        effect.setLabel(request.getLabel());
        if (request.getTargetType() == ModificationTargetType.SKILL) {
            Optional<SkillDefinition> skillOptional = skillDefinitionRepository.findById(request.getSkillDefinitionId());
            if (skillOptional.isEmpty()) {
                return badRequest("skillDefinitionId does not exist");
            }
            effect.setSkillDefinition(skillOptional.get());
        }
        return effect;
    }

    private ResponseEntity<?> validateConditionEffectRequest(ConditionEffectRequestDTO request) {
        if (request.getCondition() == null) {
            return badRequest("condition is required");
        }
        if (request.getMode() == null) {
            return badRequest("mode is required");
        }
        return null;
    }

    // Validates a SpellEffect request (existence, campaign accessibility,
    // and the LIMITED/PERMANENT field rules) and resolves the referenced
    // Spell. Returns either the resolved Spell or a ResponseEntity error.
    // The accessibility predicate is identical to
    // SpellListManagementService.setSpells's: a spell is usable if it's
    // global (campaignId == null) or belongs to this same campaign.
    private Object resolveSpellEffectSpell(SpellEffectRequestDTO request, Long campaignId) {
        if (request.getSpellId() == null) {
            return badRequest("spellId is required");
        }
        Optional<Spell> spellOptional = spellRepository.findById(request.getSpellId());
        if (spellOptional.isEmpty()) {
            return badRequest("spellId does not exist");
        }
        Spell spell = spellOptional.get();
        boolean accessible = spell.getCampaignId() == null || campaignId.equals(spell.getCampaignId());
        if (!accessible) {
            return badRequest("spellId is not accessible in this campaign");
        }
        if (request.getAccessType() == null) {
            return badRequest("accessType is required");
        }
        if (request.getAccessType() == SpellAccessType.LIMITED) {
            if (request.getMaxUses() == null || request.getMaxUses() < 1) {
                return badRequest("maxUses is required when accessType is LIMITED");
            }
            if (request.getRegainAt() == null) {
                return badRequest("regainAt is required when accessType is LIMITED");
            }
        } else {
            if (request.getMaxUses() != null || request.getRegainAt() != null) {
                return badRequest("maxUses and regainAt must be omitted when accessType is PERMANENT");
            }
        }
        return spell;
    }

    private Object resolveEffectType(String raw) {
        try {
            return EffectType.valueOf(raw);
        } catch (IllegalArgumentException e) {
            return badRequest("effectType must be one of MODIFICATION, CONDITION, SPELL");
        }
    }

    Optional<CharacterClass> findInCampaign(Long campaignId, Long classId) {
        return characterClassRepository.findById(classId)
                .filter(c -> c.getCampaignId().equals(campaignId));
    }

    ClassDTO toDto(CharacterClass entity) {
        List<FeatureDTO> features = entity.getFeatures() == null ? List.of() : entity.getFeatures().stream()
                .map(this::toDto)
                .toList();
        return new ClassDTO(entity.getId(), entity.getCampaignId(), entity.getName(), features);
    }

    FeatureDTO toDto(Feature entity) {
        List<ActionDTO> actions = entity.getActions() == null ? List.of() : entity.getActions().stream()
                .map(this::toDto)
                .toList();
        List<PassiveDTO> passives = entity.getPassives() == null ? List.of() : entity.getPassives().stream()
                .map(this::toDto)
                .toList();
        return new FeatureDTO(entity.getId(), entity.getLevel(), entity.getDescription(), entity.getMaxUses(), entity.getRegainAt(), actions, passives);
    }

    PassiveDTO toDto(Passive entity) {
        List<EffectDTO> effects = new ArrayList<>();
        if (entity.getModificationEffects() != null) {
            entity.getModificationEffects().forEach(e -> effects.add(toDto(e)));
        }
        if (entity.getConditionEffects() != null) {
            entity.getConditionEffects().forEach(e -> effects.add(toDto(e)));
        }
        if (entity.getSpellEffects() != null) {
            entity.getSpellEffects().forEach(e -> effects.add(toDto(e)));
        }
        return new PassiveDTO(entity.getId(), entity.getName(), entity.getDescription(), effects);
    }

    ModificationEffectDTO toDto(ModificationEffect entity) {
        ModificationEffectDTO dto = new ModificationEffectDTO();
        dto.setId(entity.getId());
        dto.setEffectType(EffectType.MODIFICATION);
        dto.setTargetType(entity.getTargetType());
        dto.setAdjustableValue(entity.getAdjustableValue());
        dto.setSkillDefinitionId(entity.getSkillDefinition() == null ? null : entity.getSkillDefinition().getId());
        dto.setSavingThrowAbility(entity.getSavingThrowAbility());
        dto.setSpeedType(entity.getSpeedType());
        dto.setSenseType(entity.getSenseType());
        dto.setType(entity.getType());
        dto.setValueSource(entity.getValueSource());
        dto.setFlatValue(entity.getFlatValue());
        dto.setSourceAbility(entity.getSourceAbility());
        dto.setLabel(entity.getLabel());
        return dto;
    }

    ConditionEffectDTO toDto(ConditionEffect entity) {
        ConditionEffectDTO dto = new ConditionEffectDTO();
        dto.setId(entity.getId());
        dto.setEffectType(EffectType.CONDITION);
        dto.setCondition(entity.getCondition());
        dto.setMode(entity.getMode());
        return dto;
    }

    SpellEffectDTO toDto(SpellEffect entity) {
        SpellEffectDTO dto = new SpellEffectDTO();
        dto.setId(entity.getId());
        dto.setEffectType(EffectType.SPELL);
        dto.setSpellId(entity.getSpell() == null ? null : entity.getSpell().getId());
        dto.setAccessType(entity.getAccessType());
        dto.setMaxUses(entity.getMaxUses());
        dto.setRegainAt(entity.getRegainAt());
        return dto;
    }

    ActionDTO toDto(Action entity) {
        List<DamageDTO> damages = entity.getDamages() == null ? List.of() : entity.getDamages().stream()
                .map(this::toDto)
                .toList();
        Long parentActionId = entity.getParentAction() == null ? null : entity.getParentAction().getId();
        return new ActionDTO(entity.getId(), entity.getActionType(), entity.isAttack(), entity.getDescription(),
                parentActionId, entity.getMainAbility(), entity.getRange(), entity.getDurationAmount(), entity.getDurationUnit(), damages);
    }

    DamageDTO toDto(Damage entity) {
        return new DamageDTO(entity.getId(), entity.getDie(), entity.getAmount(), entity.getBaseDamage(), entity.getDamageType());
    }

    private ResponseEntity<?> badRequest(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }

    private ResponseEntity<?> forbidden(String message) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", message));
    }
}
