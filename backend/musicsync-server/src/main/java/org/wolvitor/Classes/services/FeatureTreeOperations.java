package org.wolvitor.Classes.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Background;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.entities.FeatureRoot;
import org.wolvitor.Classes.entities.FeatureSelectionValue;
import org.wolvitor.Classes.entities.FeatureUseRow;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.repos.ActionRepository;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.FeatureRepository;
import org.wolvitor.Classes.repos.PassiveRepository;
import org.wolvitor.dtos.Classes.ActionRequestDTO;
import org.wolvitor.dtos.Classes.EffectRequestDTO;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Classes.OptionRequestDTO;
import org.wolvitor.dtos.Classes.PassiveRequestDTO;
import org.wolvitor.dtos.Classes.PickCountRowDTO;
import org.wolvitor.dtos.Classes.UseRowDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.ClassScope;
import org.wolvitor.enums.EffectType;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.SpellChoiceAccess;
import org.wolvitor.enums.UsesSource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

// The post-lookup half of every feature/action/passive/effect mutation on a
// FeatureRoot (CharacterClass, Subclass, Species, Feat or Background), shared by
// ClassManagementService, SubclassService, SpeciesService, FeatService and
// BackgroundService.
// Pre-lookup checks (campaign 404, DM 403, class lookup, and the field
// validations the ordering rule pins to running before the feature lookup)
// stay with the caller; each method here returns null on success or the
// error ResponseEntity to send as-is. Moved from ClassManagementService
// (Task 2); the feature-kind, option and pick-count rules (Subclasses
// D1-D5, A4-A6) were added in Task 3, the subclass level rules (D6, D7,
// D13) in Task 5, and the feat's nested Selections (D6-D8) in the Feats
// epic.
@Component
@RequiredArgsConstructor
public class FeatureTreeOperations {

    private final FeatureRepository featureRepository;
    private final ActionRepository actionRepository;
    private final PassiveRepository passiveRepository;
    private final ActionPassiveRules actionPassiveRules;
    private final SubclassCatalog catalog;
    private final SkillDefinitionRepository skillDefinitionRepository;
    private final CharacterClassRepository characterClassRepository;

    // Every feature of the tree: top-level features, their options, and on a
    // feat (D6) the Selections under an option and their options.
    public Optional<Feature> findInTree(FeatureRoot root, Long featureId) {
        for (Feature feature : root.getFeatures()) {
            Optional<Feature> found = findBelow(feature, featureId);
            if (found.isPresent()) {
                return found;
            }
        }
        return Optional.empty();
    }

    private static Optional<Feature> findBelow(Feature feature, Long featureId) {
        if (feature.getId().equals(featureId)) {
            return Optional.of(feature);
        }
        for (Feature child : feature.getOptions()) {
            Optional<Feature> found = findBelow(child, featureId);
            if (found.isPresent()) {
                return found;
            }
        }
        return Optional.empty();
    }

    // B3a: every root may tie a Spells Selection to a class, so the plain
    // overloads resolve the request's spellClassId themselves.
    public ResponseEntity<?> addFeature(FeatureRoot root, FeatureRequestDTO request) {
        return withSpellClass(root, request, spellClass -> addFeature(root, request, spellClass));
    }

    // The shared first step of every Selection write: the Selection rules
    // (D6-D8, B3a), then D7/D9's Spells class -- a global class or one of the
    // root's campaign (a global root could only use global classes). The
    // operation gets the class, or null for none.
    public ResponseEntity<?> withSpellClass(FeatureRoot root, FeatureRequestDTO request,
                                            Function<CharacterClass, ResponseEntity<?>> operation) {
        ResponseEntity<?> selection = selectionProblem(root, request);
        if (selection != null) {
            return selection;
        }
        if (request.getKind() != FeatureKind.CHOICE || request.getSpellClassId() == null) {
            return operation.apply(null);
        }
        Optional<CharacterClass> found = resolveSpellClass(root, request.getSpellClassId());
        if (found.isEmpty()) {
            return badRequest("spellClassId must be a global class or a class of this campaign");
        }
        return operation.apply(found.get());
    }

    // withSpellClass's lookup: a global class or one of the root's campaign.
    public Optional<CharacterClass> resolveSpellClass(FeatureRoot root, Long spellClassId) {
        return characterClassRepository.findById(spellClassId)
                .filter(c -> c.isGlobal() || Objects.equals(c.getCampaignId(), root.getCampaignId()));
    }

    // spellClass: the resolved spellClassId of a Spells Selection (see
    // withSpellClass); null for none.
    public ResponseEntity<?> addFeature(FeatureRoot root, FeatureRequestDTO request, CharacterClass spellClass) {
        // A5: options are created only through addOption, under their CHOICE.
        if (request.getKind() == FeatureKind.OPTION) {
            return badRequest("options are created under a choice feature");
        }
        if (request.getKind() == FeatureKind.SUBCLASS_SELECTION) {
            // Subclasses D7, species D7, feats D4: only a class has one.
            if (root instanceof Subclass) {
                return badRequest("a subclass can't have a Subclass Selection feature");
            }
            if (root instanceof Feat) {
                return badRequest("a feat can't have a Subclass Selection feature");
            }
            if (root instanceof Background) {
                return badRequest("a background can't have a Subclass Selection feature");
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
        ResponseEntity<?> selection = selectionProblem(root, request);
        if (selection != null) {
            return selection;
        }
        if (root instanceof Subclass subclass) {
            ResponseEntity<?> belowSelection = belowSelectionLevel(subclass, request.getLevel());
            if (belowSelection != null) {
                return belowSelection;
            }
        }

        Feature feature = new Feature(null, null, request.getLevel(), request.getDescription(),
                null, null, new ArrayList<>(), new ArrayList<>());
        feature.setName(request.getName().trim());
        feature.setKind(request.getKind());
        applyUses(feature, request.getMaxUses(), request.getUsesSource(), request.getUsesFlat(),
                request.getUsesAbility(), request.getUsesPerLevelMultiplier(), request.getUseRows(),
                request.getRegainAt());
        if (request.getKind() == FeatureKind.CHOICE) {
            feature.setSelectionType(requestedType(request));
            applySelection(feature, request, spellClass);
            // Saved by the feature's cascade.
            addPickCounts(feature, request.getPickCounts());
        }
        root.adopt(feature);
        Feature saved = featureRepository.save(feature);
        root.getFeatures().add(saved);

        return null;
    }

    public ResponseEntity<?> editFeature(FeatureRoot root, Long featureId, FeatureRequestDTO request) {
        Optional<Feature> existing = findInTree(root, featureId);
        // A missing feature, a kind change and a type change are reported by
        // the full overload, ahead of any Selection rule.
        if (existing.isEmpty() || existing.get().getKind() != request.getKind()
                || typeChangeProblem(existing.get(), request) != null) {
            return editFeature(root, featureId, request, null);
        }
        return withSpellClass(root, request, spellClass -> editFeature(root, featureId, request, spellClass));
    }

    public ResponseEntity<?> editFeature(FeatureRoot root, Long featureId, FeatureRequestDTO request,
                                         CharacterClass spellClass) {
        Optional<Feature> featureOptional = findInTree(root, featureId);
        if (featureOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Feature feature = featureOptional.get();
        if (request.getKind() != feature.getKind()) {
            return badRequest("kind can't change; delete the feature and create a new one");
        }
        if (feature.getKind() == FeatureKind.CHOICE) {
            ResponseEntity<?> typeChange = typeChangeProblem(feature, request);
            if (typeChange != null) {
                return typeChange;
            }
            ResponseEntity<?> selection = selectionProblem(root, request);
            if (selection != null) {
                return selection;
            }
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
        // I3: applyUses is a full-replace of the feature's uses. A stored
        // feature whose uses can't be expressed in the legacy maxUses shape
        // -- a formula source (ABILITY_MODIFIER/PER_LEVEL), or any useRows --
        // must not be silently downgraded by an edit that resends only
        // legacy/no uses fields at all (e.g. a client that only knows the
        // legacy shape, editing just the name). Require the formula fields
        // to be resent explicitly; a request that DOES send them behaves as
        // today (full replace), and a legacy-only feature is unaffected.
        boolean storedHasFormulaOnlyUses = (feature.getUsesSource() != null && feature.getUsesSource() != UsesSource.FLAT)
                || !feature.getUseRows().isEmpty();
        boolean requestHasFormulaFields = formulaSent(request.getUsesSource(), request.getUsesAbility(),
                request.getUsesPerLevelMultiplier(), request.getUseRows());
        // clearUses is the explicit way out: validateFeatureRequest has
        // already made sure it came with no uses fields, so applyUses below
        // writes every uses field back to null and drops every use row.
        if (storedHasFormulaOnlyUses && !requestHasFormulaFields && !Boolean.TRUE.equals(request.getClearUses())) {
            return badRequest("this feature uses a uses formula; resend it with the formula fields");
        }
        feature.setDescription(request.getDescription());
        feature.setName(request.getName().trim());
        applyUses(feature, request.getMaxUses(), request.getUsesSource(), request.getUsesFlat(),
                request.getUsesAbility(), request.getUsesPerLevelMultiplier(), request.getUseRows(),
                request.getRegainAt());
        // An OPTION's level always follows its CHOICE parent's; the
        // request's level is ignored for it.
        if (feature.getKind() != FeatureKind.OPTION) {
            feature.setLevel(request.getLevel());
        }
        if (feature.getKind() == FeatureKind.CHOICE) {
            feature.setSelectionType(currentType(feature));
            applySelection(feature, request, spellClass);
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
        ResponseEntity<?> uses = validateUses(request.getMaxUses(), request.getUsesSource(), request.getUsesFlat(),
                request.getUsesAbility(), request.getUsesPerLevelMultiplier(), request.getUseRows(),
                request.getRegainAt());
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
        // Feats D7: only an Options Selection has options.
        if (currentType(parent) != SelectionType.OPTIONS) {
            return badRequest("options can only be added to an Options Selection");
        }
        Feature option = new Feature(null, null, parent.getLevel(), request.getDescription(),
                null, null, new ArrayList<>(), new ArrayList<>());
        option.setName(request.getName().trim());
        option.setKind(FeatureKind.OPTION);
        option.setParentFeature(parent);
        applyUses(option, request.getMaxUses(), request.getUsesSource(), request.getUsesFlat(),
                request.getUsesAbility(), request.getUsesPerLevelMultiplier(), request.getUseRows(),
                request.getRegainAt());
        Feature saved = featureRepository.save(option);
        parent.getOptions().add(saved);
        return null;
    }

    // Feats D6: Feat -> Selection -> Option -> Selection, and nothing deeper.
    // The option's own CHOICE must be owned directly by the feat.
    public ResponseEntity<?> addSelection(FeatureRoot root, Long optionId, FeatureRequestDTO request,
                                          CharacterClass spellClass) {
        if (!(root instanceof Feat)) {
            return badRequest("nested Selections exist on feats only");
        }
        if (request.getKind() != FeatureKind.CHOICE) {
            return badRequest("only a Selection can be nested under an option");
        }
        Optional<Feature> optionOptional = findInTree(root, optionId);
        if (optionOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Feature option = optionOptional.get();
        if (option.getKind() != FeatureKind.OPTION) {
            return badRequest("a Selection can only be nested under an option");
        }
        if (option.getParentFeature().getParentFeature() != null) {
            return badRequest("a nested Selection's options can't hold Selections");
        }
        ResponseEntity<?> selection = selectionProblem(root, request);
        if (selection != null) {
            return selection;
        }
        Feature nested = new Feature(null, null, request.getLevel(), request.getDescription(),
                null, null, new ArrayList<>(), new ArrayList<>());
        nested.setName(request.getName().trim());
        nested.setKind(FeatureKind.CHOICE);
        nested.setSelectionType(requestedType(request));
        applySelection(nested, request, spellClass);
        addPickCounts(nested, request.getPickCounts());
        nested.setParentFeature(option);
        Feature saved = featureRepository.save(nested);
        option.getOptions().add(saved);
        return null;
    }

    // Feats D6-D8, D22, seeding spec D4: the Selection fields of a CHOICE
    // request; ignored for every other kind (D7). Every SelectionType and
    // every spell setting (including spellClassId, B3a) is allowed on every
    // FeatureRoot, except a Background, whose choices are OPTIONS or
    // PROFICIENCY with one pickCounts row (BackgroundService.validatePart
    // checks that before this runs). Root-specific: a feat's single-row pickCounts rule (D8),
    // the feat-only secondProficiencyCategory and grantsSavingThrow (B2b),
    // and classScope (class features only). A spellClassId is only checked
    // for existence here; withSpellClass resolves it. validateFeatureRequest
    // has already run, so a CHOICE has pickCounts.
    public ResponseEntity<?> selectionProblem(FeatureRoot root, FeatureRequestDTO request) {
        if (request.getKind() != FeatureKind.CHOICE) {
            return null;
        }
        SelectionType type = requestedType(request);
        boolean feat = root instanceof Feat;
        boolean abilityFields = (request.getAbilities() != null && !request.getAbilities().isEmpty())
                || request.getAbilityPurpose() != null || Boolean.TRUE.equals(request.getAllowRepeat());
        boolean spellFields = request.getSpellLevel() != null || request.getSpellClassId() != null;
        if (type != SelectionType.ABILITY && abilityFields) {
            return badRequest("abilities, abilityPurpose and allowRepeat belong to an Ability Selection");
        }
        // B2b F8: only a score-increasing Ability Selection can grant the save.
        if (Boolean.TRUE.equals(request.getGrantsSavingThrow())
                && !(type == SelectionType.ABILITY && request.getAbilityPurpose() == AbilityPurpose.SCORE_INCREASE)) {
            return badRequest("grantsSavingThrow belongs to an Ability Selection that increases scores");
        }
        // B2b: only the feat derivation honours it.
        if (!feat && Boolean.TRUE.equals(request.getGrantsSavingThrow())) {
            return badRequest("grantsSavingThrow is only supported on feats for now");
        }
        if (type != SelectionType.SPELLS && spellFields) {
            return badRequest("spellLevel and spellClassId belong to a Spells Selection");
        }
        // B3a: the filters and the availability of a Spells Selection. (Its
        // spellClassId is allowed on every root; withSpellClass resolves it.)
        boolean spellSettings = Boolean.TRUE.equals(request.getRitualOnly())
                || Boolean.TRUE.equals(request.getAttackRollOnly()) || request.getSpellAccess() != null
                || request.getSpellUses() != null || request.getSpellRegainAt() != null;
        if (type != SelectionType.SPELLS && spellSettings) {
            return badRequest("ritualOnly, attackRollOnly, spellAccess, spellUses and spellRegainAt"
                    + " belong to a Spells Selection");
        }
        if (type == SelectionType.SPELLS) {
            ResponseEntity<?> problem = spellAvailabilityProblem(request);
            if (problem != null) {
                return problem;
            }
        }
        // D4: a Proficiency Selection needs its category; FEAT and every
        // other type take none of their own (this narrowing plus the
        // ability/spell ones above are FEAT's whole fence -- it has no
        // fields of its own).
        boolean proficiencyFields = request.getProficiencyCategory() != null;
        if (type != SelectionType.PROFICIENCY && proficiencyFields) {
            return badRequest("proficiencyCategory belongs to a Proficiency Selection");
        }
        if (type == SelectionType.PROFICIENCY && request.getProficiencyCategory() == null) {
            return badRequest("a Proficiency Selection needs a proficiencyCategory");
        }
        if (type != SelectionType.PROFICIENCY && request.getSecondProficiencyCategory() != null) {
            return badRequest("secondProficiencyCategory belongs to a Proficiency Selection");
        }
        if (!feat && request.getSecondProficiencyCategory() != null) {
            return badRequest("secondProficiencyCategory is only supported on feats for now");
        }
        boolean pickFields = (request.getAllowedValues() != null && !request.getAllowedValues().isEmpty())
                || (request.getAllowedSkillIds() != null && !request.getAllowedSkillIds().isEmpty())
                || request.getProficiencyLevel() != null || request.getClassScope() != null
                || Boolean.TRUE.equals(request.getRequiresProficiency());
        if (type != SelectionType.PROFICIENCY && pickFields) {
            return badRequest("allowedValues, allowedSkillIds, proficiencyLevel, classScope and requiresProficiency"
                    + " belong to a Proficiency Selection");
        }
        if (type == SelectionType.PROFICIENCY) {
            ResponseEntity<?> problem = proficiencySelectionProblem(root, request);
            if (problem != null) {
                return problem;
            }
        }
        List<PickCountRowDTO> rows = request.getPickCounts() == null ? List.of() : request.getPickCounts();
        // D8.
        if (feat && rows.size() != 1) {
            return badRequest("a feat's Selection has exactly one pickCounts row, at level 1");
        }
        if (type == SelectionType.ABILITY) {
            if (request.getAbilities() == null || request.getAbilities().isEmpty()) {
                return badRequest("an Ability Selection needs at least one ability");
            }
            if (request.getAbilityPurpose() == null) {
                return badRequest("an Ability Selection needs a purpose: SPELLCASTING or SCORE_INCREASE");
            }
            int allowed = new HashSet<>(request.getAbilities()).size();
            // M2: every pickCounts row is checked, not just rows.get(0) --
            // a multi-row root (a class/subclass/species Selection, unlike a
            // feat's single-row one, D8) can raise its picks at a later
            // level, and a later row exceeding the cap is exactly as invalid
            // as the first one doing so.
            boolean allowRepeat = Boolean.TRUE.equals(request.getAllowRepeat());
            for (PickCountRowDTO row : rows) {
                if (!allowRepeat && row.getPicks() > allowed) {
                    return badRequest("picks can't exceed the number of allowed abilities unless allowRepeat is on");
                }
                // Ruling F1: A12 lets an ability be picked at most twice even
                // with allowRepeat on, so picks beyond 2x the allowed set
                // could never be filled.
                if (allowRepeat && row.getPicks() > 2 * allowed) {
                    return badRequest("picks can't exceed twice the number of allowed abilities, even with allowRepeat on");
                }
            }
        }
        if (type == SelectionType.SPELLS
                && (request.getSpellLevel() == null || request.getSpellLevel() < 0 || request.getSpellLevel() > 9)) {
            return badRequest("a Spells Selection needs a spellLevel between 0 and 9");
        }
        return null;
    }

    // B3a: a limited Spells Selection has uses per pick and a rest to regain
    // them on; the other availabilities have neither.
    private ResponseEntity<?> spellAvailabilityProblem(FeatureRequestDTO request) {
        Integer uses = request.getSpellUses();
        RegainAt regain = request.getSpellRegainAt();
        if (request.getSpellAccess() == SpellChoiceAccess.LIMITED) {
            if (uses == null || uses < 1 || regain == null) {
                return badRequest("a limited Spells Selection needs spellUses of at least 1 and a spellRegainAt");
            }
            if (regain != RegainAt.SHORT_REST && regain != RegainAt.LONG_REST) {
                return badRequest("spellRegainAt must be SHORT_REST or LONG_REST");
            }
        } else if (uses != null || regain != null) {
            return badRequest("spellUses and spellRegainAt are only allowed with spellAccess LIMITED");
        }
        return null;
    }

    // Character creation B2: the allowed list, grant level, class scope and
    // Expertise precondition of a Proficiency Selection.
    private ResponseEntity<?> proficiencySelectionProblem(FeatureRoot root, FeatureRequestDTO request) {
        ProficiencyCategory category = request.getProficiencyCategory();
        List<String> values = request.getAllowedValues() == null ? List.of() : request.getAllowedValues();
        List<Long> skillIds = request.getAllowedSkillIds() == null ? List.of() : request.getAllowedSkillIds();
        // B2b P4: a two-category choice is checked first so its message wins
        // over the allowed-list rules below.
        ProficiencyCategory second = request.getSecondProficiencyCategory();
        if (second == category) {
            return badRequest("secondProficiencyCategory must differ from proficiencyCategory");
        }
        if (second != null && (!values.isEmpty() || !skillIds.isEmpty() || request.getProficiencyLevel() != null
                || request.getClassScope() != null || Boolean.TRUE.equals(request.getRequiresProficiency()))) {
            return badRequest("a two-category Proficiency Selection has no allowed list, grant level or class scope");
        }
        boolean skill = category == ProficiencyCategory.SKILL;
        if (skill && !values.isEmpty()) {
            return badRequest("a Skill Selection's allowed list uses allowedSkillIds");
        }
        if (!skill && !skillIds.isEmpty()) {
            return badRequest("allowedSkillIds belong to a Skill Selection");
        }
        for (String value : values) {
            if (!FeatPrerequisites.isProficiency(category, value)) {
                return badRequest("allowedValues must be " + category.name() + " constants");
            }
        }
        if (skillIds.stream().anyMatch(Objects::isNull)
                || skillDefinitionRepository.findAllById(skillIds).size() != new HashSet<>(skillIds).size()) {
            return badRequest("unknown skill in allowedSkillIds");
        }
        if (new HashSet<>(values).size() != values.size() || new HashSet<>(skillIds).size() != skillIds.size()) {
            return badRequest("allowed values must be unique");
        }
        ProficencyLevel level = request.getProficiencyLevel();
        if (level != null && level != ProficencyLevel.FULL && level != ProficencyLevel.EXPERTISE) {
            return badRequest("proficiencyLevel must be FULL or EXPERTISE");
        }
        if (level != null && !skill) {
            return badRequest("proficiencyLevel is only allowed on a Skill Selection");
        }
        if (Boolean.TRUE.equals(request.getRequiresProficiency()) && level != ProficencyLevel.EXPERTISE) {
            return badRequest("requiresProficiency needs proficiencyLevel EXPERTISE");
        }
        ClassScope scope = request.getClassScope();
        if (scope != null && scope != ClassScope.ANY && !(root instanceof CharacterClass)) {
            return badRequest("classScope is only allowed on class features");
        }
        int allowed = values.size() + skillIds.size();
        if (allowed > 0 && request.getPickCounts() != null
                && request.getPickCounts().stream()
                        .anyMatch(row -> row != null && row.getPicks() != null && row.getPicks() > allowed)) {
            return badRequest("picks can't exceed the number of allowed values");
        }
        return null;
    }

    // D22: an absent selectionType means OPTIONS.
    public static SelectionType requestedType(FeatureRequestDTO request) {
        return request.getSelectionType() == null ? SelectionType.OPTIONS : request.getSelectionType();
    }

    // A CHOICE without a stored type (only in-memory fixtures; V31 backfilled
    // every row) counts as OPTIONS.
    public static SelectionType currentType(Feature feature) {
        return feature.getSelectionType() == null ? SelectionType.OPTIONS : feature.getSelectionType();
    }

    // Feats D7: the type is fixed at creation. Shared by this class's own
    // editFeature and FeatService.editFeature, which must run this ahead of
    // its own Selection-narrowing checks (a type change leaves the request's
    // Selection fields not matching the existing Selection's type, and that
    // narrowing check would NPE reading a field the new type never sends).
    // null for every non-CHOICE request/feature, since only a Selection has a type.
    public static ResponseEntity<?> typeChangeProblem(Feature existing, FeatureRequestDTO request) {
        if (existing.getKind() != FeatureKind.CHOICE || request.getKind() != FeatureKind.CHOICE) {
            return null;
        }
        if (requestedType(request) != currentType(existing)) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "selectionType can't change; delete the Selection and create a new one"));
        }
        return null;
    }

    // Sets exactly the fields of the feature's type and clears the rest.
    private void applySelection(Feature feature, FeatureRequestDTO request, CharacterClass spellClass) {
        SelectionType type = feature.getSelectionType();
        feature.setAbilityPurpose(type == SelectionType.ABILITY ? request.getAbilityPurpose() : null);
        feature.setAllowRepeat(type == SelectionType.ABILITY && Boolean.TRUE.equals(request.getAllowRepeat()));
        feature.getSelectionAbilities().clear();
        if (type == SelectionType.ABILITY) {
            feature.getSelectionAbilities().addAll(request.getAbilities());
        }
        feature.setSpellLevel(type == SelectionType.SPELLS ? request.getSpellLevel() : null);
        feature.setSpellClass(type == SelectionType.SPELLS ? spellClass : null);
        boolean spells = type == SelectionType.SPELLS;
        boolean limited = spells && request.getSpellAccess() == SpellChoiceAccess.LIMITED;
        feature.setRitualOnly(spells && Boolean.TRUE.equals(request.getRitualOnly()));
        feature.setAttackRollOnly(spells && Boolean.TRUE.equals(request.getAttackRollOnly()));
        feature.setSpellAccess(spells ? request.getSpellAccess() : null);
        feature.setSpellUses(limited ? request.getSpellUses() : null);
        feature.setSpellRegainAt(limited ? request.getSpellRegainAt() : null);
        feature.setProficiencyCategory(type == SelectionType.PROFICIENCY ? request.getProficiencyCategory() : null);
        boolean proficiency = type == SelectionType.PROFICIENCY;
        feature.setSecondProficiencyCategory(proficiency ? request.getSecondProficiencyCategory() : null);
        feature.setGrantsSavingThrow(type == SelectionType.ABILITY
                && request.getAbilityPurpose() == AbilityPurpose.SCORE_INCREASE
                && Boolean.TRUE.equals(request.getGrantsSavingThrow()));
        feature.setProficiencyLevel(proficiency ? request.getProficiencyLevel() : null);
        feature.setClassScope(proficiency ? request.getClassScope() : null);
        feature.setRequiresProficiency(proficiency && Boolean.TRUE.equals(request.getRequiresProficiency()));
        feature.getAllowedValues().clear();
        if (proficiency) {
            if (request.getAllowedValues() != null) {
                request.getAllowedValues()
                        .forEach(v -> feature.getAllowedValues().add(FeatureSelectionValue.value(feature, v)));
            }
            if (request.getAllowedSkillIds() != null) {
                skillDefinitionRepository.findAllById(request.getAllowedSkillIds())
                        .forEach(s -> feature.getAllowedValues().add(FeatureSelectionValue.skill(feature, s)));
            }
        }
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
        ResponseEntity<?> useCostValidation = validateUseCost(request.getUseCost(), feature);
        if (useCostValidation != null) {
            return useCostValidation;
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
        action.setUseCost(request.getUseCost() == null ? 1 : request.getUseCost());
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
        ResponseEntity<?> useCostValidation = validateUseCost(request.getUseCost(), feature);
        if (useCostValidation != null) {
            return useCostValidation;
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
        if (Boolean.TRUE.equals(request.getClearUses())
                && (request.getMaxUses() != null || request.getUsesFlat() != null || request.getRegainAt() != null
                        || formulaSent(request.getUsesSource(), request.getUsesAbility(),
                                request.getUsesPerLevelMultiplier(), request.getUseRows()))) {
            return badRequest("clearUses must be sent without any uses fields");
        }
        ResponseEntity<?> uses = validateUses(request.getMaxUses(), request.getUsesSource(), request.getUsesFlat(),
                request.getUsesAbility(), request.getUsesPerLevelMultiplier(), request.getUseRows(),
                request.getRegainAt());
        if (uses != null) {
            return uses;
        }
        if ((request.getKind() == FeatureKind.CHOICE || request.getKind() == FeatureKind.SUBCLASS_SELECTION)
                && (request.getMaxUses() != null || formulaSent(request.getUsesSource(), request.getUsesAbility(),
                        request.getUsesPerLevelMultiplier(), request.getUseRows()))) {
            return badRequest("a choice or subclass selection feature has no uses of its own");
        }
        // A6: for every kind but CHOICE this only rejects non-empty rows --
        // an OPTION edit included.
        return validatePickCounts(request.getKind(), request.getLevel(), request.getPickCounts());
    }

    // Seeding spec D3. The legacy maxUses field means (FLAT, that value) until
    // the FE editor parity epic replaces it; sending both shapes is a 400.
    ResponseEntity<?> validateUses(Integer legacyMaxUses, UsesSource usesSource, Integer usesFlat,
                                   Ability usesAbility, Integer usesPerLevelMultiplier,
                                   List<UseRowDTO> useRows, RegainAt regainAt) {
        boolean formulaSent = formulaSent(usesSource, usesAbility, usesPerLevelMultiplier, useRows);
        // M1: usesFlat alone (with no usesSource) still counts as sending
        // the formula shape for THIS check -- maxUses + usesFlat is an
        // attempt at both shapes at once even though usesFlat by itself
        // isn't enough to satisfy formulaSent's broader "was any formula
        // field sent" definition (used elsewhere by the CHOICE/SUBCLASS_
        // SELECTION rejection and the I3 edit guard, where usesFlat alone
        // is already rejected by the usesFlat-needs-a-usesSource check
        // below, so it never needs to count there).
        if (legacyMaxUses != null && (formulaSent || usesFlat != null)) {
            return badRequest("maxUses and the uses formula are mutually exclusive");
        }
        UsesSource source = usesSource;
        Integer flat = usesFlat;
        if (legacyMaxUses != null) {
            source = UsesSource.FLAT;
            flat = legacyMaxUses;
        }
        if (useRows != null && !useRows.isEmpty() && source == null) {
            return badRequest("useRows need a uses formula");
        }
        if (source == null) {
            if (flat != null) {
                return badRequest("usesFlat needs a usesSource");
            }
            if (regainAt != null) {
                return badRequest("uses are required when regainAt is set");
            }
            return null;
        }
        if (regainAt == null) {
            return badRequest("regainAt is required when uses are set");
        }
        switch (source) {
            case FLAT -> {
                if (flat == null) return badRequest("usesFlat is required when usesSource is FLAT");
                if (flat < 1) return badRequest("usesFlat must be a positive integer");
                if (usesAbility != null) return badRequest("usesAbility must be omitted when usesSource is FLAT");
                if (usesPerLevelMultiplier != null) return badRequest("usesPerLevelMultiplier must be omitted when usesSource is FLAT");
            }
            case ABILITY_MODIFIER -> {
                if (usesAbility == null) return badRequest("usesAbility is required when usesSource is ABILITY_MODIFIER");
                if (flat != null && flat < 0) return badRequest("usesFlat must be zero or positive when usesSource is ABILITY_MODIFIER");
                if (usesPerLevelMultiplier != null) return badRequest("usesPerLevelMultiplier must be omitted when usesSource is ABILITY_MODIFIER");
            }
            case PER_LEVEL -> {
                if (usesPerLevelMultiplier == null) return badRequest("usesPerLevelMultiplier is required when usesSource is PER_LEVEL");
                if (usesPerLevelMultiplier < 1) return badRequest("usesPerLevelMultiplier must be a positive integer");
                if (flat != null) return badRequest("usesFlat must be omitted when usesSource is PER_LEVEL");
                if (usesAbility != null) return badRequest("usesAbility must be omitted when usesSource is PER_LEVEL");
            }
        }
        return validateUseRows(useRows);
    }

    // Whether the request sent any part of the formula shape (as opposed to
    // the legacy maxUses shape) -- shared by validateUses' mutual-exclusion
    // check and validateFeatureRequest's CHOICE/SUBCLASS_SELECTION rule.
    private static boolean formulaSent(UsesSource usesSource, Ability usesAbility,
                                        Integer usesPerLevelMultiplier, List<UseRowDTO> useRows) {
        return usesSource != null || usesAbility != null
                || usesPerLevelMultiplier != null || (useRows != null && !useRows.isEmpty());
    }

    private ResponseEntity<?> validateUseRows(List<UseRowDTO> rows) {
        if (rows == null || rows.isEmpty()) {
            return null;
        }
        Integer previous = null;
        for (UseRowDTO row : rows) {
            if (row == null || row.getLevel() == null) {
                return badRequest("every use row needs a level");
            }
            if (row.getLevel() < 1 || row.getLevel() > 20) {
                return badRequest("use row levels must be between 1 and 20");
            }
            if (row.getMaxUses() != null && row.getMaxUses() < 1) {
                return badRequest("a use row's maxUses must be at least 1, or null for unlimited");
            }
            if (previous != null && row.getLevel() <= previous) {
                return badRequest("use row levels must be strictly increasing");
            }
            previous = row.getLevel();
        }
        return null;
    }

    // Mirrors validateUses' legacy mapping (legacyMaxUses wins and means
    // (FLAT, that value)), then writes the four formula fields + regainAt
    // and replaces useRows with the keep-matching-levels idiom of
    // replacePickCounts (same unique (feature_id, level) key, same flush
    // hazard: clearing and re-adding everything would insert the new rows
    // before Hibernate deletes the orphaned old ones, and a level held by
    // both would collide). The caller has already validated this shape.
    private static void applyUses(Feature feature, Integer legacyMaxUses, UsesSource usesSource, Integer usesFlat,
                                   Ability usesAbility, Integer usesPerLevelMultiplier, List<UseRowDTO> useRows,
                                   RegainAt regainAt) {
        UsesSource source = usesSource;
        Integer flat = usesFlat;
        if (legacyMaxUses != null) {
            source = UsesSource.FLAT;
            flat = legacyMaxUses;
        }
        feature.setUsesSource(source);
        feature.setUsesFlat(flat);
        feature.setUsesAbility(usesAbility);
        feature.setUsesPerLevelMultiplier(usesPerLevelMultiplier);
        feature.setRegainAt(regainAt);
        replaceUseRows(feature, useRows);
    }

    // Same idiom as replacePickCounts: keeps the row at every level that
    // stays (only its maxUses changes) instead of clearing and re-adding
    // everything, which would insert the new rows (IDENTITY ids) before
    // Hibernate deletes the orphaned old ones -- a level held by both the
    // old and new sets would then trip the (feature_id, level) unique key.
    // A new row's level is never held by an old row, so its early insert
    // can't collide.
    private static void replaceUseRows(Feature feature, List<UseRowDTO> rows) {
        List<UseRowDTO> requested = rows == null ? List.of() : rows;
        Map<Integer, FeatureUseRow> byLevel = new HashMap<>();
        for (FeatureUseRow existing : feature.getUseRows()) {
            byLevel.put(existing.getLevel(), existing);
        }
        List<FeatureUseRow> replaced = new ArrayList<>();
        for (UseRowDTO row : requested) {
            FeatureUseRow kept = byLevel.get(row.getLevel());
            if (kept == null) {
                replaced.add(new FeatureUseRow(null, feature, row.getLevel(), row.getMaxUses()));
            } else {
                kept.setMaxUses(row.getMaxUses());
                replaced.add(kept);
            }
        }
        feature.getUseRows().clear();
        feature.getUseRows().addAll(replaced);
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

    // Seeding spec D3 (Task 5): shared by addAction and editAction, both of
    // which already have the owning feature resolved. null useCost (=> 1)
    // always passes.
    private ResponseEntity<?> validateUseCost(Integer requestedCost, Feature feature) {
        if (requestedCost != null && requestedCost < 1) {
            return badRequest("useCost must be a positive integer");
        }
        if (requestedCost != null && requestedCost > 1 && !feature.hasUses()) {
            return badRequest("useCost above 1 needs a feature with uses");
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
