package org.wolvitor.Classes.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.CharacterSheet.entities.CharacterPick;
import org.wolvitor.CharacterSheet.repos.CharacterPickRepository;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.Classes.entities.Background;
import org.wolvitor.Classes.entities.BackgroundEquipment;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.repos.BackgroundRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.common.utils.CampaignAuthUtils;
import org.wolvitor.dtos.Backgrounds.BackgroundDTO;
import org.wolvitor.dtos.Backgrounds.BackgroundEquipmentDTO;
import org.wolvitor.dtos.Backgrounds.BackgroundEquipmentRequestDTO;
import org.wolvitor.dtos.Backgrounds.BackgroundItemDTO;
import org.wolvitor.dtos.Backgrounds.BackgroundRequestDTO;
import org.wolvitor.dtos.Backgrounds.BackgroundSummaryDTO;
import org.wolvitor.dtos.Classes.ActionRequestDTO;
import org.wolvitor.dtos.Classes.EffectRequestDTO;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Classes.OptionRequestDTO;
import org.wolvitor.dtos.Classes.PassiveRequestDTO;
import org.wolvitor.enums.EffectType;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

// The DM background routes (Part C1), built on BackgroundCatalog's visibility
// and name rules as FeatService is on FeatCatalog's. Every route is DM-only.
// A background's parts are flat (P3): there is no nested-Selection route.
@Service
@RequiredArgsConstructor
public class BackgroundService {

    private final CampaignRepository campaignRepository;
    private final BackgroundRepository backgroundRepository;
    private final CharacterRepository characterRepository;
    private final CharacterPickRepository characterPickRepository;
    private final CatalogItemRepository catalogItemRepository;
    private final BackgroundCatalog catalog;
    private final FeatureTreeOperations featureTree;
    private final ActionPassiveRules actionPassiveRules;

    public ResponseEntity<?> listBackgrounds(Long campaignId, Long userId) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }
        return ResponseEntity.ok(catalog.visible(campaignId).stream().map(BackgroundService::toSummary).toList());
    }

    public ResponseEntity<?> getBackground(Long campaignId, Long userId, Long backgroundId) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }
        Optional<Background> found = catalog.findVisible(campaignId, backgroundId);
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(toDto(found.get()));
    }

    @Transactional
    public ResponseEntity<?> createBackground(Long campaignId, Long userId, BackgroundRequestDTO request) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }
        ResponseEntity<?> nameError = validateName(request);
        if (nameError != null) {
            return nameError;
        }
        int gold = request.getGold() == null ? 0 : request.getGold();
        List<BackgroundEquipmentRequestDTO> rows = request.getEquipment() == null ? List.of() : request.getEquipment();
        Object equipmentOrError = resolveEquipment(campaignId, gold, rows);
        if (equipmentOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        Optional<ResponseEntity<?>> nameClash = catalog.nameProblem(campaignId, request.getName(), null);
        if (nameClash.isPresent()) {
            return nameClash.get();
        }

        Background background = new Background();
        background.setCampaignId(campaignId);
        background.setName(request.getName().trim());
        background.setDescription(request.getDescription());
        background.setGold(gold);
        applyEquipment(background, castEquipment(equipmentOrError));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(backgroundRepository.saveAndFlush(background)));
    }

    // A full replace: gold and equipment are required, [] for no equipment. The
    // equipment rows are replaced, so they get new ids (P5).
    @Transactional
    public ResponseEntity<?> updateBackground(Long campaignId, Long userId, Long backgroundId,
                                              BackgroundRequestDTO request) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }
        ResponseEntity<?> nameError = validateName(request);
        if (nameError != null) {
            return nameError;
        }
        if (request.getGold() == null || request.getEquipment() == null) {
            return badRequest("gold and equipment are required");
        }
        Optional<Background> found = catalog.findWritable(campaignId, backgroundId);
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Object equipmentOrError = resolveEquipment(campaignId, request.getGold(), request.getEquipment());
        if (equipmentOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        Optional<ResponseEntity<?>> nameClash = catalog.nameProblem(campaignId, request.getName(), backgroundId);
        if (nameClash.isPresent()) {
            return nameClash.get();
        }

        // Everything is validated; from here on the managed entity changes.
        Background background = found.get();
        background.setName(request.getName().trim());
        background.setDescription(request.getDescription());
        background.setGold(request.getGold());
        applyEquipment(background, castEquipment(equipmentOrError));
        return ResponseEntity.ok(toDto(backgroundRepository.saveAndFlush(background)));
    }

    @Transactional
    public ResponseEntity<?> deleteBackground(Long campaignId, Long userId, Long backgroundId) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }
        Optional<Background> found = catalog.findWritable(campaignId, backgroundId);
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        long users = characterRepository.countByLinkedBackground_Id(backgroundId);
        if (users > 0) {
            return conflict("This background has " + users + (users == 1 ? " character" : " characters")
                    + "; remove it from them first.");
        }
        backgroundRepository.delete(found.get());
        return ResponseEntity.ok().build();
    }

    // --- The background's feature tree: FeatService's tree routes without
    // nested Selections. A global or another campaign's background is a 404.
    // Every part is stored at level 1 (P3). ---

    @Transactional
    public ResponseEntity<?> addFeature(Long campaignId, Long userId, Long backgroundId,
                                        FeatureRequestDTO request) {
        return onWritable(campaignId, userId, backgroundId, HttpStatus.CREATED,
                () -> validatePart(request),
                background -> featureTree.withSpellClass(background, request,
                        spellClass -> featureTree.addFeature(background, request, spellClass)));
    }

    @Transactional
    public ResponseEntity<?> editFeature(Long campaignId, Long userId, Long backgroundId, Long featureId,
                                         FeatureRequestDTO request) {
        return onWritable(campaignId, userId, backgroundId, HttpStatus.OK,
                () -> validatePart(request),
                background -> {
                    ResponseEntity<?> narrowing = narrowingProblem(background, featureId, request);
                    return narrowing != null ? narrowing : featureTree.editFeature(background, featureId, request);
                });
    }

    // Part C2: a part can't go while a pick references it or an option of it
    // (FeatService's rule: character_picks would cascade, losing the picks).
    @Transactional
    public ResponseEntity<?> removeFeature(Long campaignId, Long userId, Long backgroundId, Long featureId) {
        return onWritable(campaignId, userId, backgroundId, HttpStatus.OK, () -> null,
                background -> {
                    Optional<Feature> part = featureTree.findInTree(background, featureId);
                    if (part.isPresent()) {
                        List<Long> ids = new ArrayList<>(List.of(part.get().getId()));
                        part.get().getOptions().forEach(option -> ids.add(option.getId()));
                        if (characterPickRepository.existsBySelectionFeature_IdInOrOptionFeature_IdIn(ids, ids)) {
                            return conflict("a character has picked '" + part.get().getName()
                                    + "' or something inside it; it can't be deleted");
                        }
                    }
                    return featureTree.removeFeature(background, featureId);
                });
    }

    // Part C2: an edit may not strand a pick. A request the tree would reject
    // anyway (wrong kind, type change, bad Selection fields) is left for its 400.
    private ResponseEntity<?> narrowingProblem(Background background, Long featureId, FeatureRequestDTO request) {
        Optional<Feature> existing = featureTree.findInTree(background, featureId);
        if (existing.isEmpty() || existing.get().getKind() != FeatureKind.CHOICE
                || request.getKind() != FeatureKind.CHOICE
                || FeatureTreeOperations.typeChangeProblem(existing.get(), request) != null
                || featureTree.selectionProblem(background, request) != null) {
            return null;
        }
        Feature selection = existing.get();
        List<CharacterPick> picks = characterPickRepository.findBySelectionFeature_Id(selection.getId());
        int allowedPicks = request.getPickCounts().get(0).getPicks();
        Map<Long, Integer> picksByCharacter = new HashMap<>();
        for (CharacterPick pick : picks) {
            int made = picksByCharacter.merge(pick.getCharacter().getId(), 1, Integer::sum);
            if (made > allowedPicks) {
                return conflict("a character made " + made + " picks for '" + selection.getName()
                        + "'; it can't allow fewer");
            }
        }
        if (FeatureTreeOperations.currentType(selection) == SelectionType.PROFICIENCY) {
            for (CharacterPick pick : picks) {
                if (!stillOffered(pick, request)) {
                    String picked = pick.getSkillDefinition() != null
                            ? pick.getSkillDefinition().getName() : pick.getProficiencyValue();
                    return conflict("a character picked '" + picked + "' for '" + selection.getName()
                            + "'; keep it in the allowed list");
                }
            }
        }
        return null;
    }

    // An empty allowed list offers everything of its category.
    private static boolean stillOffered(CharacterPick pick, FeatureRequestDTO request) {
        ProficiencyCategory category = request.getProficiencyCategory();
        if (pick.getSkillDefinition() != null) {
            List<Long> allowed = request.getAllowedSkillIds() == null ? List.of() : request.getAllowedSkillIds();
            return category == ProficiencyCategory.SKILL
                    && (allowed.isEmpty() || allowed.contains(pick.getSkillDefinition().getId()));
        }
        List<String> allowed = request.getAllowedValues() == null ? List.of() : request.getAllowedValues();
        return FeatPrerequisites.isProficiency(category, pick.getProficiencyValue())
                && (allowed.isEmpty() || allowed.contains(pick.getProficiencyValue()));
    }

    @Transactional
    public ResponseEntity<?> addOption(Long campaignId, Long userId, Long backgroundId, Long choiceId,
                                       OptionRequestDTO request) {
        return onWritable(campaignId, userId, backgroundId, HttpStatus.CREATED, () -> null,
                background -> featureTree.addOption(background, choiceId, request));
    }

    @Transactional
    public ResponseEntity<?> addAction(Long campaignId, Long userId, Long backgroundId, Long featureId,
                                       ActionRequestDTO request) {
        return onWritable(campaignId, userId, backgroundId, HttpStatus.CREATED, () -> null,
                background -> featureTree.addAction(background, featureId, request));
    }

    @Transactional
    public ResponseEntity<?> editAction(Long campaignId, Long userId, Long backgroundId, Long featureId,
                                        Long actionId, ActionRequestDTO request) {
        return onWritable(campaignId, userId, backgroundId, HttpStatus.OK, () -> null,
                background -> featureTree.editAction(background, featureId, actionId, request));
    }

    @Transactional
    public ResponseEntity<?> removeAction(Long campaignId, Long userId, Long backgroundId, Long featureId,
                                          Long actionId) {
        return onWritable(campaignId, userId, backgroundId, HttpStatus.OK, () -> null,
                background -> featureTree.removeAction(background, featureId, actionId));
    }

    @Transactional
    public ResponseEntity<?> addPassive(Long campaignId, Long userId, Long backgroundId, Long featureId,
                                        PassiveRequestDTO request) {
        return onWritable(campaignId, userId, backgroundId, HttpStatus.CREATED,
                () -> validatePassive(request),
                background -> featureTree.addPassive(background, featureId, request));
    }

    @Transactional
    public ResponseEntity<?> editPassive(Long campaignId, Long userId, Long backgroundId, Long featureId,
                                         Long passiveId, PassiveRequestDTO request) {
        return onWritable(campaignId, userId, backgroundId, HttpStatus.OK,
                () -> validatePassive(request),
                background -> featureTree.editPassive(background, featureId, passiveId, request));
    }

    @Transactional
    public ResponseEntity<?> removePassive(Long campaignId, Long userId, Long backgroundId, Long featureId,
                                           Long passiveId) {
        return onWritable(campaignId, userId, backgroundId, HttpStatus.OK, () -> null,
                background -> featureTree.removePassive(background, featureId, passiveId));
    }

    @Transactional
    public ResponseEntity<?> addEffect(Long campaignId, Long userId, Long backgroundId, Long featureId,
                                       Long passiveId, EffectRequestDTO request) {
        return onWritable(campaignId, userId, backgroundId, HttpStatus.CREATED, () -> null,
                background -> featureTree.addEffect(background, featureId, passiveId, request));
    }

    @Transactional
    public ResponseEntity<?> editEffect(Long campaignId, Long userId, Long backgroundId, Long featureId,
                                        Long passiveId, String effectTypeRaw, Long effectId,
                                        EffectRequestDTO request) {
        Object effectTypeOrError = actionPassiveRules.resolveEffectType(effectTypeRaw);
        return onWritable(campaignId, userId, backgroundId, HttpStatus.OK,
                () -> {
                    if (effectTypeOrError instanceof ResponseEntity<?> error) {
                        return error;
                    }
                    if (request.getEffectType() != effectTypeOrError) {
                        return badRequest("effectType in the URL must match effectType in the request body");
                    }
                    return null;
                },
                background -> featureTree.editEffect(background, featureId, passiveId,
                        (EffectType) effectTypeOrError, effectId, request));
    }

    @Transactional
    public ResponseEntity<?> removeEffect(Long campaignId, Long userId, Long backgroundId, Long featureId,
                                          Long passiveId, String effectTypeRaw, Long effectId) {
        Object effectTypeOrError = actionPassiveRules.resolveEffectType(effectTypeRaw);
        return onWritable(campaignId, userId, backgroundId, HttpStatus.OK,
                () -> effectTypeOrError instanceof ResponseEntity<?> error ? error : null,
                background -> featureTree.removeEffect(background, featureId, passiveId,
                        (EffectType) effectTypeOrError, effectId));
    }

    // P3: a background part has no level of its own; it is always 1.
    private ResponseEntity<?> validatePart(FeatureRequestDTO request) {
        if (request == null) {
            return badRequest("body is required");
        }
        request.setLevel(1);
        ResponseEntity<?> problem = featureTree.validateFeatureRequest(request);
        if (problem != null) {
            return problem;
        }
        if (request.getKind() == FeatureKind.CHOICE) {
            SelectionType type = FeatureTreeOperations.requestedType(request);
            if (type != SelectionType.OPTIONS && type != SelectionType.PROFICIENCY) {
                return badRequest("a background's choice is Options or Proficiency");
            }
            if (request.getPickCounts() == null || request.getPickCounts().size() != 1) {
                return badRequest("a background's choice has exactly one pickCounts row, at level 1");
            }
        }
        return null;
    }

    private ResponseEntity<?> validatePassive(PassiveRequestDTO request) {
        if (Boolean.TRUE.equals(request.getRequiresAttunement())) {
            return badRequest("requiresAttunement is only allowed on item passives");
        }
        return actionPassiveRules.validatePassiveRequest(request);
    }

    private ResponseEntity<?> onWritable(Long campaignId, Long userId, Long backgroundId, HttpStatus success,
                                         Supplier<ResponseEntity<?>> preLookupValidation,
                                         Function<Background, ResponseEntity<?>> operation) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }
        ResponseEntity<?> validation = preLookupValidation.get();
        if (validation != null) {
            return validation;
        }
        Optional<Background> found = catalog.findWritable(campaignId, backgroundId);
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Background background = found.get();
        ResponseEntity<?> error = operation.apply(background);
        if (error != null) {
            return error;
        }
        return ResponseEntity.status(success).body(toDto(background));
    }

    // --- starting gold and equipment ---

    // Checks gold and every equipment row, and builds the rows (without a
    // background yet) or answers a 400. Nothing managed is touched here.
    private Object resolveEquipment(Long campaignId, int gold, List<BackgroundEquipmentRequestDTO> rows) {
        if (gold < 0) {
            return badRequest("gold can't be negative");
        }
        List<BackgroundEquipment> built = new ArrayList<>();
        for (BackgroundEquipmentRequestDTO row : rows) {
            if (row == null || row.getItemIds() == null || row.getItemIds().isEmpty()) {
                return badRequest("an equipment row needs at least one item");
            }
            int quantity = row.getQuantity() == null ? 1 : row.getQuantity();
            if (quantity < 1) {
                return badRequest("quantity must be at least 1");
            }
            String label = row.getLabel() == null || row.getLabel().isBlank() ? null : row.getLabel().trim();
            if (label != null && label.length() > 255) {
                return badRequest("label must be at most 255 characters");
            }
            Set<Long> seen = new HashSet<>();
            List<CatalogItem> items = new ArrayList<>();
            for (Long itemId : row.getItemIds()) {
                Optional<CatalogItem> item = itemId == null ? Optional.empty() : visibleItem(campaignId, itemId);
                if (item.isEmpty()) {
                    return badRequest("Unknown item.");
                }
                if (!seen.add(itemId)) {
                    return badRequest("an item is listed twice in one equipment row");
                }
                items.add(item.get());
            }
            BackgroundEquipment equipment = new BackgroundEquipment();
            equipment.setPosition(built.size());
            equipment.setQuantity(quantity);
            equipment.setLabel(label);
            equipment.setItems(items);
            built.add(equipment);
        }
        return built;
    }

    // A global item or one of this campaign's; another campaign's looks unknown.
    private Optional<CatalogItem> visibleItem(Long campaignId, Long itemId) {
        return catalogItemRepository.findById(itemId)
                .filter(item -> item.getCampaignId() == null || item.getCampaignId().equals(campaignId));
    }

    @SuppressWarnings("unchecked")
    private static List<BackgroundEquipment> castEquipment(Object resolved) {
        return (List<BackgroundEquipment>) resolved;
    }

    private static void applyEquipment(Background background, List<BackgroundEquipment> rows) {
        background.getEquipment().clear();
        for (BackgroundEquipment row : rows) {
            row.setBackground(background);
            background.getEquipment().add(row);
        }
    }

    // --- mapping and helpers ---

    private ResponseEntity<?> validateName(BackgroundRequestDTO request) {
        if (request == null || request.getName() == null || request.getName().isBlank()) {
            return badRequest("name is required");
        }
        if (request.getName().trim().length() > 120) {
            return badRequest("name must be at most 120 characters");
        }
        return null;
    }

    private static BackgroundSummaryDTO toSummary(Background background) {
        BackgroundSummaryDTO dto = new BackgroundSummaryDTO();
        dto.setId(background.getId());
        dto.setName(background.getName());
        dto.setGlobal(background.isGlobal());
        return dto;
    }

    BackgroundDTO toDto(Background background) {
        BackgroundDTO dto = new BackgroundDTO();
        dto.setId(background.getId());
        dto.setCampaignId(background.getCampaignId());
        dto.setGlobal(background.isGlobal());
        dto.setName(background.getName());
        dto.setDescription(background.getDescription());
        dto.setGold(background.getGold());
        dto.setFeatures(background.getFeatures().stream().map(FeatureDtoMapper::toDto).toList());
        dto.setEquipment(background.getEquipment().stream().map(BackgroundService::toEquipmentDto).toList());
        return dto;
    }

    private static BackgroundEquipmentDTO toEquipmentDto(BackgroundEquipment row) {
        BackgroundEquipmentDTO dto = new BackgroundEquipmentDTO();
        dto.setId(row.getId());
        dto.setQuantity(row.getQuantity());
        dto.setLabel(row.getLabel());
        dto.setItems(row.getItems().stream().map(item -> {
            BackgroundItemDTO itemDto = new BackgroundItemDTO();
            itemDto.setId(item.getId());
            itemDto.setName(item.getName());
            return itemDto;
        }).toList());
        return dto;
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
