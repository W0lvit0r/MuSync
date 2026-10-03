package org.wolvitor.Classes.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.CharacterSheet.entities.CharacterFeatPick;
import org.wolvitor.CharacterSheet.repos.CharacterFeatPickRepository;
import org.wolvitor.CharacterSheet.repos.CharacterFeatRepository;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.FeatPrerequisite;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.FeatPrerequisiteRepository;
import org.wolvitor.Classes.repos.FeatRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.utils.CampaignAuthUtils;
import org.wolvitor.dtos.Classes.ActionRequestDTO;
import org.wolvitor.dtos.Classes.EffectRequestDTO;
import org.wolvitor.dtos.Classes.FeatureDTO;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Classes.OptionRequestDTO;
import org.wolvitor.dtos.Classes.PassiveRequestDTO;
import org.wolvitor.dtos.Feats.FeatDTO;
import org.wolvitor.dtos.Feats.FeatPrerequisiteDTO;
import org.wolvitor.dtos.Feats.FeatPrerequisiteRequestDTO;
import org.wolvitor.dtos.Feats.FeatRequestDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.EffectType;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

// The DM feat routes (feats D1-D3, D9, D20, D22; A7, A10), built on
// FeatCatalog's visibility and name rules. Every route is DM-only.
@Service
@RequiredArgsConstructor
public class FeatService {

    private final CampaignRepository campaignRepository;
    private final FeatRepository featRepository;
    private final FeatPrerequisiteRepository featPrerequisiteRepository;
    private final CharacterClassRepository characterClassRepository;
    private final CharacterFeatPickRepository characterFeatPickRepository;
    private final FeatPickRules pickRules;
    private final CharacterFeatRepository characterFeatRepository;
    private final FeatCatalog catalog;
    private final FeatureTreeOperations featureTree;
    private final ActionPassiveRules actionPassiveRules;

    public ResponseEntity<?> listFeats(Long campaignId, Long userId) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }
        return ResponseEntity.ok(catalog.visible(campaignId).stream().map(this::toDto).toList());
    }

    public ResponseEntity<?> getFeat(Long campaignId, Long userId, Long featId) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }
        Optional<Feat> found = catalog.findVisible(campaignId, featId);
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(toDto(found.get()));
    }

    @Transactional
    public ResponseEntity<?> createFeat(Long campaignId, Long userId, FeatRequestDTO request) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }
        ResponseEntity<?> nameError = validateName(request);
        if (nameError != null) {
            return nameError;
        }
        List<FeatPrerequisiteRequestDTO> prerequisites =
                request.getPrerequisites() == null ? List.of() : request.getPrerequisites();
        ResponseEntity<?> prerequisiteError = prerequisitesProblem(campaignId, null, prerequisites);
        if (prerequisiteError != null) {
            return prerequisiteError;
        }
        Optional<ResponseEntity<?>> nameClash = catalog.nameProblem(campaignId, request.getName(), null);
        if (nameClash.isPresent()) {
            return nameClash.get();
        }

        Feat feat = new Feat(null, campaignId, request.getName().trim());
        feat.setDescription(request.getDescription());
        feat.setRepeatable(Boolean.TRUE.equals(request.getRepeatable()));
        feat.getPrerequisites().addAll(buildPrerequisites(feat, campaignId, prerequisites));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(featRepository.save(feat)));
    }

    @Transactional
    public ResponseEntity<?> updateFeat(Long campaignId, Long userId, Long featId, FeatRequestDTO request) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }
        ResponseEntity<?> nameError = validateName(request);
        if (nameError != null) {
            return nameError;
        }
        // D22, A7: a full replace; a missing list or flag would silently wipe it.
        if (request.getPrerequisites() == null || request.getRepeatable() == null) {
            return badRequest("prerequisites and repeatable are required; send [] for no prerequisites");
        }
        Optional<Feat> found = catalog.findWritable(campaignId, featId);
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        ResponseEntity<?> prerequisiteError = prerequisitesProblem(campaignId, featId, request.getPrerequisites());
        if (prerequisiteError != null) {
            return prerequisiteError;
        }
        Optional<ResponseEntity<?>> nameClash = catalog.nameProblem(campaignId, request.getName(), featId);
        if (nameClash.isPresent()) {
            return nameClash.get();
        }

        Feat feat = found.get();
        // D20: a character may hold a repeatable feat more than once.
        if (feat.isRepeatable() && !request.getRepeatable()) {
            int holders = characterFeatRepository.findCharacterIdsHoldingFeatMoreThanOnce(featId).size();
            if (holders > 0) {
                return conflict(holders + (holders == 1 ? " character has " : " characters have ")
                        + feat.getName() + " more than once; it must stay repeatable");
            }
        }
        feat.setName(request.getName().trim());
        feat.setDescription(request.getDescription());
        feat.setRepeatable(request.getRepeatable());
        feat.getPrerequisites().clear();
        feat.getPrerequisites().addAll(buildPrerequisites(feat, campaignId, request.getPrerequisites()));
        return ResponseEntity.ok(toDto(featRepository.save(feat)));
    }

    @Transactional
    public ResponseEntity<?> deleteFeat(Long campaignId, Long userId, Long featId) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }
        Optional<Feat> found = catalog.findWritable(campaignId, featId);
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Feat feat = found.get();
        // D20.
        long rows = characterFeatRepository.countByFeat_Id(featId);
        if (rows > 0) {
            return conflict(feat.getName() + " is linked to " + rows
                    + (rows == 1 ? " character feat row" : " character feat rows") + "; unlink it first");
        }
        List<FeatPrerequisite> dependents = featPrerequisiteRepository.findByRequiredFeat_Id(featId);
        if (!dependents.isEmpty()) {
            return conflict(feat.getName() + " is a prerequisite of '" + dependents.get(0).getFeat().getName()
                    + "'; remove that prerequisite first");
        }
        featRepository.delete(feat);
        return ResponseEntity.ok().build();
    }

    // --- The feat's feature tree: SpeciesService's tree routes with speciesId
    // replaced by featId, plus nested Selections (D6). A global or another
    // campaign's feat is a 404. Every part is stored at level 1 (D5, A8). ---

    @Transactional
    public ResponseEntity<?> addFeature(Long campaignId, Long userId, Long featId, FeatureRequestDTO request) {
        return onWritable(campaignId, userId, featId, HttpStatus.CREATED,
                () -> validatePart(request),
                feat -> withSpellClass(feat, request,
                        spellClass -> featureTree.addFeature(feat, request, spellClass)));
    }

    @Transactional
    public ResponseEntity<?> editFeature(Long campaignId, Long userId, Long featId, Long featureId,
                                         FeatureRequestDTO request) {
        return onWritable(campaignId, userId, featId, HttpStatus.OK,
                () -> validatePart(request),
                feat -> {
                    Optional<Feature> existing = featureTree.findInTree(feat, featureId);
                    // Feats D7: the type is fixed at creation (ruling: shared with
                    // FeatureTreeOperations.editFeature via typeChangeProblem, not
                    // duplicated). Must run ahead of narrowingProblem below: a type
                    // change leaves the request's Selection fields (abilities,
                    // spellLevel...) not matching the existing Selection's type, and
                    // narrowingProblem would NPE reading a field the new type never sends.
                    if (existing.isPresent()) {
                        ResponseEntity<?> typeChange = FeatureTreeOperations.typeChangeProblem(existing.get(), request);
                        if (typeChange != null) {
                            return typeChange;
                        }
                    }
                    return withSpellClass(feat, request,
                            spellClass -> {
                                if (existing.isPresent()) {
                                    ResponseEntity<?> narrowing = narrowingProblem(feat, existing.get(), request, spellClass);
                                    if (narrowing != null) {
                                        return narrowing;
                                    }
                                }
                                return featureTree.editFeature(feat, featureId, request, spellClass);
                            });
                });
    }

    // D20: a part can't go while a pick references it or anything inside it.
    @Transactional
    public ResponseEntity<?> removeFeature(Long campaignId, Long userId, Long featId, Long featureId) {
        return onWritable(campaignId, userId, featId, HttpStatus.OK, () -> null,
                feat -> {
                    Optional<Feature> part = featureTree.findInTree(feat, featureId);
                    if (part.isPresent()) {
                        List<Long> ids = subtreeIds(part.get());
                        if (characterFeatPickRepository.existsBySelectionFeature_IdInOrOptionFeature_IdIn(ids, ids)) {
                            return conflict("a character has picked '" + part.get().getName()
                                    + "' or something inside it; it can't be deleted");
                        }
                    }
                    return featureTree.removeFeature(feat, featureId);
                });
    }

    @Transactional
    public ResponseEntity<?> addOption(Long campaignId, Long userId, Long featId, Long choiceId,
                                       OptionRequestDTO request) {
        return onWritable(campaignId, userId, featId, HttpStatus.CREATED, () -> null,
                feat -> featureTree.addOption(feat, choiceId, request));
    }

    // D6: a Selection under an option of one of the feat's own Selections.
    @Transactional
    public ResponseEntity<?> addSelection(Long campaignId, Long userId, Long featId, Long optionId,
                                          FeatureRequestDTO request) {
        return onWritable(campaignId, userId, featId, HttpStatus.CREATED,
                () -> validatePart(request),
                feat -> withSpellClass(feat, request,
                        spellClass -> featureTree.addSelection(feat, optionId, request, spellClass)));
    }

    @Transactional
    public ResponseEntity<?> addAction(Long campaignId, Long userId, Long featId, Long featureId,
                                       ActionRequestDTO request) {
        return onWritable(campaignId, userId, featId, HttpStatus.CREATED, () -> null,
                feat -> featureTree.addAction(feat, featureId, request));
    }

    @Transactional
    public ResponseEntity<?> editAction(Long campaignId, Long userId, Long featId, Long featureId, Long actionId,
                                        ActionRequestDTO request) {
        return onWritable(campaignId, userId, featId, HttpStatus.OK, () -> null,
                feat -> featureTree.editAction(feat, featureId, actionId, request));
    }

    @Transactional
    public ResponseEntity<?> removeAction(Long campaignId, Long userId, Long featId, Long featureId, Long actionId) {
        return onWritable(campaignId, userId, featId, HttpStatus.OK, () -> null,
                feat -> featureTree.removeAction(feat, featureId, actionId));
    }

    @Transactional
    public ResponseEntity<?> addPassive(Long campaignId, Long userId, Long featId, Long featureId,
                                        PassiveRequestDTO request) {
        return onWritable(campaignId, userId, featId, HttpStatus.CREATED,
                () -> validatePassive(request),
                feat -> featureTree.addPassive(feat, featureId, request));
    }

    @Transactional
    public ResponseEntity<?> editPassive(Long campaignId, Long userId, Long featId, Long featureId, Long passiveId,
                                         PassiveRequestDTO request) {
        return onWritable(campaignId, userId, featId, HttpStatus.OK,
                () -> validatePassive(request),
                feat -> featureTree.editPassive(feat, featureId, passiveId, request));
    }

    @Transactional
    public ResponseEntity<?> removePassive(Long campaignId, Long userId, Long featId, Long featureId, Long passiveId) {
        return onWritable(campaignId, userId, featId, HttpStatus.OK, () -> null,
                feat -> featureTree.removePassive(feat, featureId, passiveId));
    }

    @Transactional
    public ResponseEntity<?> addEffect(Long campaignId, Long userId, Long featId, Long featureId, Long passiveId,
                                       EffectRequestDTO request) {
        return onWritable(campaignId, userId, featId, HttpStatus.CREATED, () -> null,
                feat -> featureTree.addEffect(feat, featureId, passiveId, request));
    }

    @Transactional
    public ResponseEntity<?> editEffect(Long campaignId, Long userId, Long featId, Long featureId, Long passiveId,
                                        String effectTypeRaw, Long effectId, EffectRequestDTO request) {
        Object effectTypeOrError = actionPassiveRules.resolveEffectType(effectTypeRaw);
        return onWritable(campaignId, userId, featId, HttpStatus.OK,
                () -> {
                    if (effectTypeOrError instanceof ResponseEntity<?> error) {
                        return error;
                    }
                    if (request.getEffectType() != effectTypeOrError) {
                        return badRequest("effectType in the URL must match effectType in the request body");
                    }
                    return null;
                },
                feat -> featureTree.editEffect(feat, featureId, passiveId, (EffectType) effectTypeOrError,
                        effectId, request));
    }

    @Transactional
    public ResponseEntity<?> removeEffect(Long campaignId, Long userId, Long featId, Long featureId, Long passiveId,
                                          String effectTypeRaw, Long effectId) {
        Object effectTypeOrError = actionPassiveRules.resolveEffectType(effectTypeRaw);
        return onWritable(campaignId, userId, featId, HttpStatus.OK,
                () -> effectTypeOrError instanceof ResponseEntity<?> error ? error : null,
                feat -> featureTree.removeEffect(feat, featureId, passiveId, (EffectType) effectTypeOrError,
                        effectId));
    }

    // D5, A8: a feat part has no level of its own; it is always 1.
    private ResponseEntity<?> validatePart(FeatureRequestDTO request) {
        if (request == null) {
            return badRequest("body is required");
        }
        request.setLevel(1);
        return featureTree.validateFeatureRequest(request);
    }

    // The shared first step of every Selection write: the Selection rules
    // (D6-D8), then D7/D9's Spells class -- a global class or one of the
    // feat's campaign (a global feat could only use global classes). The
    // operation gets the class, or null for none.
    private ResponseEntity<?> withSpellClass(Feat feat, FeatureRequestDTO request,
                                             Function<CharacterClass, ResponseEntity<?>> operation) {
        ResponseEntity<?> selection = featureTree.selectionProblem(feat, request);
        if (selection != null) {
            return selection;
        }
        if (request.getKind() != FeatureKind.CHOICE || request.getSpellClassId() == null) {
            return operation.apply(null);
        }
        Optional<CharacterClass> found = characterClassRepository.findById(request.getSpellClassId())
                .filter(c -> c.isGlobal() || Objects.equals(c.getCampaignId(), feat.getCampaignId()));
        if (found.isEmpty()) {
            return badRequest("spellClassId must be a global class or a class of this campaign");
        }
        return operation.apply(found.get());
    }

    // D20: an edit may not strand an existing pick. Only a same-type CHOICE
    // edit gets here with picks to check; the caller rejects a type change
    // with a 400 before this runs.
    private ResponseEntity<?> narrowingProblem(Feat feat, Feature selection, FeatureRequestDTO request,
                                               CharacterClass spellClass) {
        if (selection.getKind() != FeatureKind.CHOICE
                || request.getKind() != FeatureKind.CHOICE
                || FeatureTreeOperations.currentType(selection) != FeatureTreeOperations.requestedType(request)) {
            return null;
        }
        List<CharacterFeatPick> picks = characterFeatPickRepository.findBySelectionFeature_Id(selection.getId());
        if (picks.isEmpty()) {
            return null;
        }
        if (selection.getSelectionType() == SelectionType.ABILITY) {
            Set<Ability> allowed = new HashSet<>(request.getAbilities());
            boolean repeat = Boolean.TRUE.equals(request.getAllowRepeat());
            Map<Long, List<Ability>> byRow = new LinkedHashMap<>();
            for (CharacterFeatPick pick : picks) {
                byRow.computeIfAbsent(pick.getCharacterFeat().getId(), id -> new ArrayList<>()).add(pick.getAbility());
            }
            for (List<Ability> abilities : byRow.values()) {
                for (Ability ability : abilities) {
                    if (!allowed.contains(ability)) {
                        return conflict("a character picked " + ability + " for '" + selection.getName()
                                + "'; keep it in the allowed abilities");
                    }
                    if (!repeat && abilities.stream().filter(ability::equals).count() > 1) {
                        return conflict("a character picked " + ability + " twice for '" + selection.getName()
                                + "'; allowRepeat must stay on");
                    }
                }
            }
        }
        if (selection.getSelectionType() == SelectionType.SPELLS) {
            Long newClassId = spellClass == null ? null : spellClass.getId();
            for (CharacterFeatPick pick : picks) {
                if (!pickRules.spellPassesFilter(feat.getCampaignId(), pick.getSpell(), request.getSpellLevel(),
                        newClassId)) {
                    return conflict("a character picked '" + pick.getSpell().getName() + "' for '"
                            + selection.getName() + "'; the new spell filter would exclude it");
                }
            }
        }
        return null;
    }

    // The part and everything below it (options, nested Selections, their options).
    private static List<Long> subtreeIds(Feature part) {
        List<Long> ids = new ArrayList<>();
        collectIds(part, ids);
        return ids;
    }

    private static void collectIds(Feature feature, Collection<Long> ids) {
        ids.add(feature.getId());
        for (Feature child : feature.getOptions()) {
            collectIds(child, ids);
        }
    }

    private ResponseEntity<?> validatePassive(PassiveRequestDTO request) {
        if (Boolean.TRUE.equals(request.getRequiresAttunement())) {
            return badRequest("requiresAttunement is only allowed on item passives");
        }
        return actionPassiveRules.validatePassiveRequest(request);
    }

    private ResponseEntity<?> onWritable(Long campaignId, Long userId, Long featId, HttpStatus success,
                                         Supplier<ResponseEntity<?>> preLookupValidation,
                                         Function<Feat, ResponseEntity<?>> operation) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }
        ResponseEntity<?> validation = preLookupValidation.get();
        if (validation != null) {
            return validation;
        }
        Optional<Feat> found = catalog.findWritable(campaignId, featId);
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Feat feat = found.get();
        ResponseEntity<?> error = operation.apply(feat);
        if (error != null) {
            return error;
        }
        return ResponseEntity.status(success).body(toDto(feat));
    }

    // --- prerequisites (D9) ---

    private ResponseEntity<?> prerequisitesProblem(Long campaignId, Long ownId,
                                                   List<FeatPrerequisiteRequestDTO> prerequisites) {
        for (FeatPrerequisiteRequestDTO prerequisite : prerequisites) {
            ResponseEntity<?> problem = prerequisiteProblem(campaignId, ownId, prerequisite);
            if (problem != null) {
                return problem;
            }
        }
        return null;
    }

    private ResponseEntity<?> prerequisiteProblem(Long campaignId, Long ownId, FeatPrerequisiteRequestDTO p) {
        if (p == null || p.getType() == null) {
            return badRequest("every prerequisite needs a type");
        }
        return switch (p.getType()) {
            case MIN_LEVEL -> p.getValue() == null || p.getValue() < 1 || p.getValue() > 20
                    ? badRequest("a MIN_LEVEL prerequisite needs a value between 1 and 20") : null;
            case MIN_ABILITY -> p.getValue() == null || p.getValue() < 1 || p.getValue() > 30
                    || p.getAbilities() == null || p.getAbilities().isEmpty()
                    ? badRequest("a MIN_ABILITY prerequisite needs a value between 1 and 30 and at least one ability")
                    : null;
            case SPELLCASTING -> null;
            case PROFICIENCY -> proficiencyProblem(p);
            case FEAT -> requiredFeatProblem(campaignId, ownId, p.getRequiredFeatId());
            case TEXT -> textProblem(p.getText());
        };
    }

    private ResponseEntity<?> proficiencyProblem(FeatPrerequisiteRequestDTO p) {
        if (p.getProficiencyCategory() == null || p.getProficiencyValue() == null) {
            return badRequest("a PROFICIENCY prerequisite needs a proficiencyCategory and a proficiencyValue");
        }
        if (p.getProficiencyCategory() == org.wolvitor.enums.ProficiencyCategory.LANGUAGE) {
            return badRequest("LANGUAGE is not allowed as a feat prerequisite");
        }
        if (!FeatPrerequisites.isProficiency(p.getProficiencyCategory(), p.getProficiencyValue())) {
            return badRequest("'" + p.getProficiencyValue() + "' is not a " + p.getProficiencyCategory()
                    + " proficiency");
        }
        return null;
    }

    // D9: a global feat, or a feat of the same campaign, and never the feat itself.
    private ResponseEntity<?> requiredFeatProblem(Long campaignId, Long ownId, Long requiredFeatId) {
        if (requiredFeatId == null) {
            return badRequest("a FEAT prerequisite needs a requiredFeatId");
        }
        if (requiredFeatId.equals(ownId)) {
            return badRequest("a feat can't require itself");
        }
        if (catalog.findVisible(campaignId, requiredFeatId).isEmpty()) {
            return badRequest("requiredFeatId must be a global feat or a feat of this campaign");
        }
        return null;
    }

    private ResponseEntity<?> textProblem(String text) {
        if (text == null || text.isBlank()) {
            return badRequest("a TEXT prerequisite needs text");
        }
        if (text.trim().length() > 500) {
            return badRequest("prerequisite text must be at most 500 characters");
        }
        return null;
    }

    // The requests passed prerequisitesProblem; only the type's own fields are kept.
    private List<FeatPrerequisite> buildPrerequisites(Feat feat, Long campaignId,
                                                      List<FeatPrerequisiteRequestDTO> requests) {
        List<FeatPrerequisite> rows = new ArrayList<>();
        for (int i = 0; i < requests.size(); i++) {
            FeatPrerequisiteRequestDTO request = requests.get(i);
            FeatPrerequisite row = new FeatPrerequisite(null, feat, i, request.getType());
            switch (request.getType()) {
                case MIN_LEVEL -> row.setValue(request.getValue());
                case MIN_ABILITY -> {
                    row.setValue(request.getValue());
                    row.getAbilities().addAll(request.getAbilities());
                }
                case PROFICIENCY -> {
                    row.setProficiencyCategory(request.getProficiencyCategory());
                    row.setProficiencyValue(request.getProficiencyValue());
                }
                case FEAT -> row.setRequiredFeat(catalog.findVisible(campaignId, request.getRequiredFeatId())
                        .orElseThrow());
                case TEXT -> row.setText(request.getText().trim());
                case SPELLCASTING -> {
                }
            }
            rows.add(row);
        }
        return rows;
    }

    // --- mapping and helpers ---

    private ResponseEntity<?> validateName(FeatRequestDTO request) {
        if (request == null || request.getName() == null || request.getName().isBlank()) {
            return badRequest("name is required");
        }
        if (request.getName().trim().length() > 120) {
            return badRequest("name must be at most 120 characters");
        }
        return null;
    }

    FeatDTO toDto(Feat feat) {
        List<FeatPrerequisiteDTO> prerequisites = feat.getPrerequisites().stream()
                .map(FeatService::prerequisiteDto)
                .toList();
        List<FeatureDTO> features = feat.getFeatures().stream()
                .map(FeatureDtoMapper::toDto)
                .toList();
        return new FeatDTO(feat.getId(), feat.getCampaignId(), feat.isGlobal(), feat.getName(),
                feat.getDescription(), feat.isRepeatable(), prerequisites, features);
    }

    // Also the member-readable creation catalogue's mapping (B2b).
    public static FeatPrerequisiteDTO prerequisiteDto(FeatPrerequisite p) {
        Feat required = p.getRequiredFeat();
        return new FeatPrerequisiteDTO(p.getId(), p.getType(), p.getValue(),
                p.getAbilities().stream().sorted().toList(), p.getProficiencyCategory(), p.getProficiencyValue(),
                required == null ? null : required.getId(), required == null ? null : required.getName(),
                p.getText());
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

    private ResponseEntity<?> badRequest(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }

    private ResponseEntity<?> conflict(String message) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", message));
    }
}
