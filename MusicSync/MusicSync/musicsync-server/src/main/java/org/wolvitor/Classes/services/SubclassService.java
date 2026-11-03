package org.wolvitor.Classes.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;
import org.wolvitor.CharacterSheet.repos.CharacterClassEntryRepository;
import org.wolvitor.CharacterSheet.repos.ClassSpellBudgetRepository;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.SubclassRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.utils.CampaignAuthUtils;
import org.wolvitor.dtos.Classes.ActionRequestDTO;
import org.wolvitor.dtos.Classes.ClassSpellBudgetRowDTO;
import org.wolvitor.dtos.Classes.ClassSpellBudgetsRequestDTO;
import org.wolvitor.dtos.Classes.EffectRequestDTO;
import org.wolvitor.dtos.Classes.FeatureDTO;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Classes.OptionRequestDTO;
import org.wolvitor.dtos.Classes.PassiveRequestDTO;
import org.wolvitor.dtos.Classes.SubclassDTO;
import org.wolvitor.dtos.Classes.SubclassGroupDTO;
import org.wolvitor.dtos.Classes.SubclassRequestDTO;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.enums.EffectType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

// The DM subclass routes (Subclasses D6-D13, A2): CRUD built on
// SubclassCatalog's effective-set and name rules, and the subclass's own
// feature tree through FeatureTreeOperations (Task 5).
@Service
@RequiredArgsConstructor
public class SubclassService {

    private final CampaignRepository campaignRepository;
    private final CharacterClassRepository characterClassRepository;
    private final SubclassRepository subclassRepository;
    private final CharacterClassEntryRepository characterClassEntryRepository;
    private final SubclassCatalog catalog;
    private final FeatureTreeOperations featureTree;
    private final PickedPartGuards pickedPartGuards;
    private final ActionPassiveRules actionPassiveRules;
    // Task 9 (Subclasses D5): this subclass's own spell-budget rows --
    // getSubclass reads them, and setBudgets replaces them. Same
    // cross-module dependency direction as ClassManagementService's own
    // ClassSpellBudgetRepository field.
    private final ClassSpellBudgetRepository classSpellBudgetRepository;

    public ResponseEntity<?> listGroups(Long campaignId, Long userId) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }

        List<CharacterClass> classes = new ArrayList<>(characterClassRepository.findGlobalClasses());
        classes.addAll(characterClassRepository.findByCampaignId(campaignId));
        List<Subclass> readable = catalog.readable(campaignId);

        List<SubclassGroupDTO> groups = classes.stream()
                .map(cls -> catalog.selectionFeature(cls).map(feature -> toGroupDto(cls, feature, campaignId, readable)))
                .filter(Optional::isPresent)
                .map(Optional::get)
                .toList();
        return ResponseEntity.ok(groups);
    }

    public ResponseEntity<?> getSubclass(Long campaignId, Long userId, Long subclassId) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }

        Optional<Subclass> found = findReadable(campaignId, subclassId);
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Subclass subclass = found.get();
        return ResponseEntity.ok(toDto(subclass, false, classSpellBudgetRepository.findBySubclass_Id(subclass.getId())));
    }

    @Transactional
    public ResponseEntity<?> createSubclass(Long campaignId, Long userId, SubclassRequestDTO request) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }
        if (request == null || request.getName() == null || request.getName().isBlank()) {
            return badRequest("name is required");
        }
        if (request.getName().trim().length() > 120) {
            return badRequest("name must be at most 120 characters");
        }
        if (request.getClassId() == null) {
            return badRequest("classId is required");
        }
        Optional<CharacterClass> classOptional = characterClassRepository.findById(request.getClassId())
                .filter(c -> c.isGlobal() || campaignId.equals(c.getCampaignId()));
        if (classOptional.isEmpty()) {
            return badRequest("classId must be a global class or a class of this campaign");
        }
        CharacterClass cls = classOptional.get();
        if (catalog.selectionFeature(cls).isEmpty()) {
            return badRequest(cls.getName() + " has no Subclass Selection feature");
        }
        Optional<ResponseEntity<?>> problem = catalog.nameProblem(cls, campaignId, request.getName(), null);
        if (problem.isPresent()) {
            return problem.get();
        }

        Optional<ResponseEntity<?>> listProblem =
                spellListProblem(campaignId, request.getSpellListClassId(), request.getCasterProgression());
        if (listProblem.isPresent()) {
            return listProblem.get();
        }

        Subclass subclass = new Subclass(null, cls, campaignId, request.getName().trim());
        subclass.setCasterProgression(request.getCasterProgression());
        subclass.setSpellcastingAbility(request.getSpellcastingAbility());
        if (request.getSpellListClassId() != null) {
            subclass.setSpellListClass(characterClassRepository.findById(request.getSpellListClassId()).orElseThrow());
        }
        Subclass saved = subclassRepository.save(subclass);
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(saved, false));
    }

    @Transactional
    public ResponseEntity<?> renameSubclass(Long campaignId, Long userId, Long subclassId, SubclassRequestDTO request) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }
        if (request == null || request.getName() == null || request.getName().isBlank()) {
            return badRequest("name is required");
        }
        if (request.getName().trim().length() > 120) {
            return badRequest("name must be at most 120 characters");
        }

        Optional<Subclass> found = findWritable(campaignId, subclassId);
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Subclass subclass = found.get();

        Optional<ResponseEntity<?>> problem =
                catalog.nameProblem(subclass.getParentClass(), campaignId, request.getName(), subclassId);
        if (problem.isPresent()) {
            return problem.get();
        }

        // P1: checked before anything is applied, so a 400 leaves the managed
        // subclass untouched. The progression it must cast with is the one
        // this PUT sets, else the stored one.
        CasterProgression effectiveProgression = request.getCasterProgression() != null
                ? request.getCasterProgression() : subclass.getCasterProgression();
        if (request.isClearSpellListClass() && request.getSpellListClassId() != null) {
            return badRequest("Send either spellListClassId or clearSpellListClass, not both.");
        }
        Optional<ResponseEntity<?>> listProblem =
                spellListProblem(campaignId, request.getSpellListClassId(), effectiveProgression);
        if (listProblem.isPresent()) {
            return listProblem.get();
        }

        subclass.setName(request.getName().trim());
        // Same null-means-unchanged rule as CharacterClass.casterProgression
        // on ClassManagementService.editClass: null means "leave it," not
        // "clear it," so a name-only PUT (the DM rename flow's actual body)
        // doesn't silently wipe a subclass's own spellcasting override.
        // There's deliberately no way to clear it back to null through this
        // API -- NONE is the explicit value for "this subclass grants no
        // casting of its own."
        if (request.getCasterProgression() != null) {
            subclass.setCasterProgression(request.getCasterProgression());
        }
        // Same null-means-unchanged rule; only clearCasterProgression clears it (A12).
        if (request.getSpellcastingAbility() != null) {
            subclass.setSpellcastingAbility(request.getSpellcastingAbility());
        }
        // Same null-means-unchanged rule; only clearCasterProgression clears it.
        if (request.getSpellListClassId() != null) {
            subclass.setSpellListClass(characterClassRepository.findById(request.getSpellListClassId()).orElseThrow());
        }
        // An explicit clear, or a subclass that stops casting, drops the list
        // (a non-casting subclass must not keep an inert one).
        if (request.isClearSpellListClass() || effectiveProgression == CasterProgression.NONE) {
            subclass.setSpellListClass(null);
        }
        Subclass saved = subclassRepository.save(subclass);
        return ResponseEntity.ok(toDto(saved, false));
    }

    // P1: the spell-list class must be visible to the campaign (global or its
    // own) and only a subclass that casts can name one. A null id is no
    // request at all.
    private Optional<ResponseEntity<?>> spellListProblem(Long campaignId, Long spellListClassId,
                                                         CasterProgression progression) {
        if (spellListClassId == null) {
            return Optional.empty();
        }
        boolean visible = characterClassRepository.findById(spellListClassId)
                .filter(c -> c.isGlobal() || campaignId.equals(c.getCampaignId()))
                .isPresent();
        if (!visible) {
            return Optional.of(badRequest("Unknown class."));
        }
        if (progression == null || progression == CasterProgression.NONE) {
            return Optional.of(badRequest("Only a casting subclass can name a spell list."));
        }
        return Optional.empty();
    }

    // The only way back to "inherit from class" once renameSubclass has set
    // an override -- renameSubclass's own null-means-unchanged rule (see
    // above) means a PUT can never clear casterProgression back to null.
    // Same guard order as renameSubclass/deleteSubclass: campaign 404 ->
    // DM-only -> findWritable (global or another campaign's subclass ->
    // 404). Clearing an already-null progression is a 200 no-op, not an
    // error.
    @Transactional
    public ResponseEntity<?> clearCasterProgression(Long campaignId, Long userId, Long subclassId) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }

        Optional<Subclass> found = findWritable(campaignId, subclassId);
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Subclass subclass = found.get();
        subclass.setCasterProgression(null);
        // A12: the casting ability goes with the progression it belongs to.
        subclass.setSpellcastingAbility(null);
        // P1: so does the spell list it named.
        subclass.setSpellListClass(null);
        Subclass saved = subclassRepository.save(subclass);
        return ResponseEntity.ok(toDto(saved, false));
    }

    @Transactional
    public ResponseEntity<?> deleteSubclass(Long campaignId, Long userId, Long subclassId) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }

        Optional<Subclass> found = findWritable(campaignId, subclassId);
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        long users = characterClassEntryRepository.countByLinkedSubclass_Id(subclassId);
        if (users > 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message",
                    users + (users == 1 ? " character class entry uses" : " character class entries use")
                            + " this subclass; assign them another subclass first"));
        }
        subclassRepository.delete(found.get());
        return ResponseEntity.ok().build();
    }

    // Mirrors ClassManagementService.setBudgets exactly -- same validation,
    // same replace pattern, same flush-between-delete-and-saveAll reasoning
    // (class_spell_budgets' V32 partial unique index on
    // (class_id, subclass_id, class_level) WHERE subclass_id IS NOT NULL
    // makes the same reordering hazard possible here). @Transactional: the
    // delete and the saveAll are both or neither.
    //
    // deleteBySubclass_Id, not deleteByCharacterClass_IdAndSubclassIsNull:
    // this route owns exactly one subclass's rows, never the class's own
    // rows and never another subclass's rows under the same class.
    @Transactional
    public ResponseEntity<?> setBudgets(Long campaignId, Long userId, Long subclassId, ClassSpellBudgetsRequestDTO request) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }

        // findWritable, not findReadable: a global (read-only) subclass
        // never matches, so this is a 404, never a silent no-op on shared
        // SRD data -- same contract as ClassManagementService.setBudgets
        // against a global class.
        Optional<Subclass> found = findWritable(campaignId, subclassId);
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (request == null || request.getRows() == null) {
            return badRequest("rows is required");
        }
        Set<Integer> levels = new HashSet<>();
        for (ClassSpellBudgetRowDTO row : request.getRows()) {
            if (row == null || row.getClassLevel() == null || row.getClassLevel() < 1 || row.getClassLevel() > 20
                    || !levels.add(row.getClassLevel())) {
                return badRequest("each row needs a unique classLevel from 1 to 20");
            }
            if ((row.getCantripsKnown() != null && row.getCantripsKnown() < 0)
                    || (row.getSpellsKnown() != null && row.getSpellsKnown() < 0)) {
                return badRequest("counts must be 0 or more");
            }
        }
        Subclass subclass = found.get();
        classSpellBudgetRepository.deleteBySubclass_Id(subclassId);
        classSpellBudgetRepository.flush();
        List<ClassSpellBudget> saved = classSpellBudgetRepository.saveAll(request.getRows().stream()
                .map(r -> {
                    ClassSpellBudget row = new ClassSpellBudget(null, subclass.getParentClass(), r.getClassLevel(),
                            r.getCantripsKnown(), r.getSpellsKnown());
                    row.setSubclass(subclass);
                    return row;
                })
                .toList());
        return ResponseEntity.ok(toDto(subclass, false, saved));
    }

    // --- The subclass's own feature tree: the ClassManagementService
    // feature/option/action/passive/effect routes with classId replaced by
    // subclassId. Same order: DM check, the field validation that runs before
    // the lookup, the writable-subclass lookup (a global or another
    // campaign's subclass is a 404), then FeatureTreeOperations. ---

    @Transactional
    public ResponseEntity<?> addFeature(Long campaignId, Long userId, Long subclassId, FeatureRequestDTO request) {
        return onWritable(campaignId, userId, subclassId, HttpStatus.CREATED,
                () -> featureTree.validateFeatureRequest(request),
                subclass -> featureTree.addFeature(subclass, request));
    }

    @Transactional
    public ResponseEntity<?> editFeature(Long campaignId, Long userId, Long subclassId, Long featureId,
                                         FeatureRequestDTO request) {
        return onWritable(campaignId, userId, subclassId, HttpStatus.OK,
                () -> featureTree.validateFeatureRequest(request),
                subclass -> {
                    ResponseEntity<?> narrowing = pickedPartGuards.narrowingProblem(subclass, featureId, request);
                    return narrowing != null ? narrowing : featureTree.editFeature(subclass, featureId, request);
                });
    }

    // A picked part, or one holding a picked option or an attached feat, can't go.
    @Transactional
    public ResponseEntity<?> removeFeature(Long campaignId, Long userId, Long subclassId, Long featureId) {
        return onWritable(campaignId, userId, subclassId, HttpStatus.OK, () -> null,
                subclass -> {
                    ResponseEntity<?> picked = pickedPartGuards.removalProblem(subclass, featureId);
                    return picked != null ? picked : featureTree.removeFeature(subclass, featureId);
                });
    }

    @Transactional
    public ResponseEntity<?> addOption(Long campaignId, Long userId, Long subclassId, Long choiceId,
                                       OptionRequestDTO request) {
        return onWritable(campaignId, userId, subclassId, HttpStatus.CREATED, () -> null,
                subclass -> featureTree.addOption(subclass, choiceId, request));
    }

    @Transactional
    public ResponseEntity<?> addAction(Long campaignId, Long userId, Long subclassId, Long featureId,
                                       ActionRequestDTO request) {
        return onWritable(campaignId, userId, subclassId, HttpStatus.CREATED, () -> null,
                subclass -> featureTree.addAction(subclass, featureId, request));
    }

    @Transactional
    public ResponseEntity<?> editAction(Long campaignId, Long userId, Long subclassId, Long featureId, Long actionId,
                                        ActionRequestDTO request) {
        return onWritable(campaignId, userId, subclassId, HttpStatus.OK, () -> null,
                subclass -> featureTree.editAction(subclass, featureId, actionId, request));
    }

    @Transactional
    public ResponseEntity<?> removeAction(Long campaignId, Long userId, Long subclassId, Long featureId, Long actionId) {
        return onWritable(campaignId, userId, subclassId, HttpStatus.OK, () -> null,
                subclass -> featureTree.removeAction(subclass, featureId, actionId));
    }

    @Transactional
    public ResponseEntity<?> addPassive(Long campaignId, Long userId, Long subclassId, Long featureId,
                                        PassiveRequestDTO request) {
        return onWritable(campaignId, userId, subclassId, HttpStatus.CREATED,
                () -> validatePassive(request),
                subclass -> featureTree.addPassive(subclass, featureId, request));
    }

    @Transactional
    public ResponseEntity<?> editPassive(Long campaignId, Long userId, Long subclassId, Long featureId, Long passiveId,
                                         PassiveRequestDTO request) {
        return onWritable(campaignId, userId, subclassId, HttpStatus.OK,
                () -> validatePassive(request),
                subclass -> featureTree.editPassive(subclass, featureId, passiveId, request));
    }

    @Transactional
    public ResponseEntity<?> removePassive(Long campaignId, Long userId, Long subclassId, Long featureId, Long passiveId) {
        return onWritable(campaignId, userId, subclassId, HttpStatus.OK, () -> null,
                subclass -> featureTree.removePassive(subclass, featureId, passiveId));
    }

    @Transactional
    public ResponseEntity<?> addEffect(Long campaignId, Long userId, Long subclassId, Long featureId, Long passiveId,
                                       EffectRequestDTO request) {
        return onWritable(campaignId, userId, subclassId, HttpStatus.CREATED, () -> null,
                subclass -> featureTree.addEffect(subclass, featureId, passiveId, request));
    }

    @Transactional
    public ResponseEntity<?> editEffect(Long campaignId, Long userId, Long subclassId, Long featureId, Long passiveId,
                                        String effectTypeRaw, Long effectId, EffectRequestDTO request) {
        // Resolving the path segment is side-effect free; its error is only
        // returned after the DM check, as in ClassManagementService.
        Object effectTypeOrError = actionPassiveRules.resolveEffectType(effectTypeRaw);
        return onWritable(campaignId, userId, subclassId, HttpStatus.OK,
                () -> {
                    if (effectTypeOrError instanceof ResponseEntity<?> error) {
                        return error;
                    }
                    if (request.getEffectType() != effectTypeOrError) {
                        return badRequest("effectType in the URL must match effectType in the request body");
                    }
                    return null;
                },
                subclass -> featureTree.editEffect(subclass, featureId, passiveId, (EffectType) effectTypeOrError,
                        effectId, request));
    }

    @Transactional
    public ResponseEntity<?> removeEffect(Long campaignId, Long userId, Long subclassId, Long featureId, Long passiveId,
                                          String effectTypeRaw, Long effectId) {
        Object effectTypeOrError = actionPassiveRules.resolveEffectType(effectTypeRaw);
        return onWritable(campaignId, userId, subclassId, HttpStatus.OK,
                () -> effectTypeOrError instanceof ResponseEntity<?> error ? error : null,
                subclass -> featureTree.removeEffect(subclass, featureId, passiveId, (EffectType) effectTypeOrError,
                        effectId));
    }

    private ResponseEntity<?> validatePassive(PassiveRequestDTO request) {
        if (Boolean.TRUE.equals(request.getRequiresAttunement())) {
            return badRequest("requiresAttunement is only allowed on item passives");
        }
        return actionPassiveRules.validatePassiveRequest(request);
    }

    // The shared preamble of the tree routes: DM check, pre-lookup
    // validation, writable lookup, the operation, then the refreshed DTO.
    private ResponseEntity<?> onWritable(Long campaignId, Long userId, Long subclassId, HttpStatus success,
                                         Supplier<ResponseEntity<?>> preLookupValidation,
                                         Function<Subclass, ResponseEntity<?>> operation) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }
        ResponseEntity<?> validation = preLookupValidation.get();
        if (validation != null) {
            return validation;
        }

        Optional<Subclass> found = findWritable(campaignId, subclassId);
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Subclass subclass = found.get();
        ResponseEntity<?> error = operation.apply(subclass);
        if (error != null) {
            return error;
        }
        return ResponseEntity.status(success).body(toDto(subclass, false));
    }

    SubclassDTO toDto(Subclass subclass, boolean inherited) {
        return toDto(subclass, inherited, List.of());
    }

    SubclassDTO toDto(Subclass subclass, boolean inherited, List<ClassSpellBudget> budgets) {
        List<FeatureDTO> features = subclass.getFeatures() == null ? List.of() : subclass.getFeatures().stream()
                .map(FeatureDtoMapper::toDto)
                .toList();
        SubclassDTO dto = new SubclassDTO(subclass.getId(), subclass.getParentClass().getId(),
                subclass.getParentClass().getName(), subclass.getCampaignId(), subclass.getName(), inherited, features);
        dto.setCasterProgression(subclass.getCasterProgression());
        dto.setSpellcastingAbility(subclass.getSpellcastingAbility());
        // A lazy proxy answers getId() without a statement.
        dto.setSpellListClassId(subclass.getSpellListClass() == null ? null : subclass.getSpellListClass().getId());
        dto.setBudgets(budgets.stream()
                .sorted(Comparator.comparingInt(ClassSpellBudget::getClassLevel))
                .map(b -> new ClassSpellBudgetRowDTO(b.getClassLevel(), b.getCantripsKnown(), b.getSpellsKnown()))
                .toList());
        return dto;
    }

    private SubclassGroupDTO toGroupDto(CharacterClass cls, Feature selectionFeature, Long campaignId, List<Subclass> readable) {
        List<SubclassDTO> subclasses = catalog.effectiveSet(cls, campaignId, readable).stream()
                .map(e -> toDto(e.subclass(), e.inherited()))
                .toList();
        return new SubclassGroupDTO(cls.getId(), cls.getName(), cls.getCampaignId(),
                selectionFeature.getName(), selectionFeature.getLevel(), subclasses);
    }

    private ResponseEntity<?> dmOnly(Long campaignId, Long userId) {
        Optional<Campaign> campaign = campaignRepository.findById(campaignId);
        if (campaign.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaign.get(), userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "only the campaign's DM can access DM-Space"));
        }
        return null;
    }

    Optional<Subclass> findReadable(Long campaignId, Long subclassId) {
        return subclassRepository.findById(subclassId)
                .filter(s -> s.isGlobal() || campaignId.equals(s.getCampaignId()));
    }

    Optional<Subclass> findWritable(Long campaignId, Long subclassId) {
        return subclassRepository.findById(subclassId)
                .filter(s -> campaignId.equals(s.getCampaignId()));
    }

    private ResponseEntity<?> badRequest(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }
}
