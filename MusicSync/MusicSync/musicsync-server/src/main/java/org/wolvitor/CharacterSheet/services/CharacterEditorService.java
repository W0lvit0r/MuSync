package org.wolvitor.CharacterSheet.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.derived.ActiveFeatureResolver;
import org.wolvitor.CharacterSheet.derived.CharacterChoices;
import org.wolvitor.CharacterSheet.derived.DerivedSheet;
import org.wolvitor.CharacterSheet.derived.PickIndex;
import org.wolvitor.CharacterSheet.derived.SheetCalculator;
import org.wolvitor.CharacterSheet.derived.SpellcastingAbilities;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.CharacterFeatPick;
import org.wolvitor.CharacterSheet.entities.CharacterPick;
import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.CharacterSheet.entities.CharacterSpell;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.CharacterSheet.repos.CharacterSpellRepository;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.CharacterSheet.utils.CharacterDtoAssembler;
import org.wolvitor.CharacterSheet.entities.CharacterBackgroundReplacement;
import org.wolvitor.Classes.entities.Background;
import org.wolvitor.Classes.entities.BackgroundEquipment;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.FeatureRepository;
import org.wolvitor.Classes.repos.SpeciesRepository;
import org.wolvitor.Classes.repos.SubclassRepository;
import org.wolvitor.Classes.services.BackgroundCatalog;
import org.wolvitor.Classes.services.FeatCatalog;
import org.wolvitor.Classes.services.FeatFeatures;
import org.wolvitor.Classes.services.FeatPrerequisites;
import org.wolvitor.Classes.services.SpeciesLinker;
import org.wolvitor.Inventory.entities.InventoryItem;
import org.wolvitor.Inventory.repos.InventoryItemRepository;
import org.wolvitor.Inventory.services.CharacterInventoryService;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.utils.CampaignAuthUtils;
import org.wolvitor.dtos.CharacterSheet.CharacterDraftDTO;
import org.wolvitor.dtos.CharacterSheet.ClassEntryDraftDTO;
import org.wolvitor.dtos.CharacterSheet.DraftFieldErrorDTO;
import org.wolvitor.dtos.CharacterSheet.EditorFeatDTO;
import org.wolvitor.dtos.CharacterSheet.FeatDraftDTO;
import org.wolvitor.dtos.CharacterSheet.StoredProficienciesDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficencyLevel;

import org.wolvitor.CharacterSheet.entities.SenseEntry;
import org.wolvitor.CharacterSheet.entities.SpeedEntry;
import org.wolvitor.Modifications.entities.CharacterValueModification;
import org.wolvitor.Modifications.entities.Modification;
import org.wolvitor.Modifications.entities.SavingThrowModification;
import org.wolvitor.Modifications.entities.SenseModification;
import org.wolvitor.Modifications.entities.SkillModification;
import org.wolvitor.Modifications.entities.SpeedModification;
import org.wolvitor.dtos.CharacterSheet.BackgroundDraftDTO;
import org.wolvitor.dtos.CharacterSheet.BackgroundReplacementDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterEditorDTO;
import org.wolvitor.dtos.CharacterSheet.FeatScoreIncreaseDTO;
import org.wolvitor.dtos.CharacterSheet.ImportAdjustmentRowDTO;
import org.wolvitor.dtos.CharacterSheet.PickDraftDTO;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.Predicate;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

// Creates and updates a native character from a validated
// draft. Only inputs are stored; every sheet value is derived at read time.
@Service
@RequiredArgsConstructor
public class CharacterEditorService {

    private final CampaignRepository campaignRepository;
    private final CharacterRepository characterRepository;
    private final CharacterClassRepository characterClassRepository;
    private final SubclassRepository subclassRepository;
    private final SpeciesRepository speciesRepository;
    private final SpeciesLinker speciesLinker;
    private final SkillDefinitionRepository skillDefinitionRepository;
    private final CharacterDraftValidator validator;
    private final CharacterDtoAssembler characterDtoAssembler;
    private final CharacterInventoryService characterInventoryService;
    private final CharacterSpellRepository characterSpellRepository;
    private final FeatureRepository featureRepository;
    private final FeatCatalog featCatalog;
    private final SheetCalculator sheetCalculator;
    private final SpellRepository spellRepository;
    private final ClassSpellRules classSpellRules;
    private final BackgroundCatalog backgroundCatalog;
    private final InventoryItemRepository inventoryItemRepository;

    @Transactional
    public ResponseEntity<?> create(Long campaignId, Long userId, CharacterDraftDTO draft) {
        Optional<Campaign> campaign = campaignRepository.findById(campaignId);
        if (campaign.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isMember(campaign.get(), userId)) {
            return CharacterInventoryService.forbidden("only members of this campaign can create characters");
        }
        List<DraftFieldErrorDTO> errors = validator.validate(campaignId, draft);
        if (!errors.isEmpty()) {
            return CharacterDraftValidator.invalid(errors);
        }
        Character character = new Character();
        character.setCampaignId(campaignId);
        character.setOwnerId(userId);
        // P3: native characters get every standard skill, unproficient. Before
        // applyDraft, which adds a row for a picked skill only when it is missing.
        skillDefinitionRepository.findStandard().stream()
                .forEach(def -> addSkillRow(character, def));
        DraftSpells draftSpells = draftSpells(character, draft);
        List<NewFeat> newRows = applyDraft(character, draft, campaignId);
        List<DraftFieldErrorDTO> rejected = errorsAfterApply(character, draft, newRows, draftSpells);
        if (!rejected.isEmpty()) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            return CharacterDraftValidator.invalid(rejected);
        }
        Character saved = characterRepository.save(character);
        applyChosenSpells(saved, draft, userId);
        applyBackgroundItems(saved, draft, null);
        return ResponseEntity.status(HttpStatus.CREATED).body(characterDtoAssembler.toDto(saved));
    }

    private static final String EDIT_FORBIDDEN =
            "only the character's owner or the campaign's DM can edit this character";
    private static final String KIND_MESSAGE = "kind must be one of VALUE, SAVE, SKILL, SPEED, SENSE";

    // The editor's prefill: the stored inputs (never derived values), the
    // import adjustments, and the imported classes with no linked class.
    @Transactional(readOnly = true)
    public ResponseEntity<?> getForEdit(Long campaignId, Long userId, Long characterId) {
        Object accessOrError = characterInventoryService.findCharacter(campaignId, characterId);
        if (accessOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        CharacterInventoryService.CharacterAccess access = (CharacterInventoryService.CharacterAccess) accessOrError;
        if (!access.isOwner(userId) && !access.isDm(userId)) {
            return CharacterInventoryService.forbidden(EDIT_FORBIDDEN);
        }
        return ResponseEntity.ok(toEditorDto(access.character()));
    }

    // Spec C8: an imported character's "Imported adjustment" rows stay fixed
    // deltas, so this never re-targets them (no ImportAdjustmentService here).
    // B2b P1: the outermost transaction (the controller has none), so a
    // rejected save is rolled back by setRollbackOnly alone.
    @Transactional
    public ResponseEntity<?> update(Long campaignId, Long userId, Long characterId, CharacterDraftDTO draft) {
        Object accessOrError = characterInventoryService.findCharacterForUpdate(campaignId, characterId);
        if (accessOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        CharacterInventoryService.CharacterAccess access = (CharacterInventoryService.CharacterAccess) accessOrError;
        if (!access.isOwner(userId) && !access.isDm(userId)) {
            return CharacterInventoryService.forbidden(EDIT_FORBIDDEN);
        }
        Character character = access.character();
        // An imported score above 20 stays saveable while unchanged.
        List<DraftFieldErrorDTO> errors = validator.validate(campaignId, draft, baseScores(character),
                CharacterChoices.proficientBaseline(character), character);
        if (!errors.isEmpty()) {
            return CharacterDraftValidator.invalid(errors);
        }
        // Before the draft is applied: it drops class entries with their spell rows.
        DraftSpells draftSpells = draftSpells(character, draft);
        Long linkedBefore = character.getLinkedBackground() == null ? null : character.getLinkedBackground().getId();
        List<NewFeat> newRows = applyDraft(character, draft, campaignId);
        List<DraftFieldErrorDTO> rejected = errorsAfterApply(character, draft, newRows, draftSpells);
        if (!rejected.isEmpty()) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            return CharacterDraftValidator.invalid(rejected);
        }
        Character saved = characterRepository.save(character);
        applyChosenSpells(saved, draft, userId);
        applyBackgroundItems(saved, draft, linkedBefore);
        return ResponseEntity.ok(characterDtoAssembler.toDto(saved));
    }

    // The checks that need the character as the draft leaves it; any error
    // rolls the whole save back (B2b P1). Feat prerequisites first.
    private List<DraftFieldErrorDTO> errorsAfterApply(Character character, CharacterDraftDTO draft,
                                                      List<NewFeat> newRows, DraftSpells draftSpells) {
        // B2b F5/P1: only feats that are new in this save must meet their prerequisites.
        List<DraftFieldErrorDTO> unmet = newFeatPrerequisiteErrors(character, newRows);
        return unmet.isEmpty() ? spellCountErrors(character, draft, draftSpells) : unmet;
    }

    // B3b: what the count check needs of the spell lists a draft sends, read
    // BEFORE the draft is applied. storedByClassId: per class id of an entry
    // with a list, its chosen spells as stored (P7; ClassSpellDraftRules.
    // storedChosen, the validator's baseline -- empty on create). spells:
    // every stored spell row's spell plus the spells the lists add.
    private record DraftSpells(Map<Long, Set<Long>> storedByClassId, Map<Long, Spell> spells) {

        Set<Long> stored(Long classId) {
            return storedByClassId.getOrDefault(classId, Set.of());
        }

        boolean isNew(ClassEntryDraftDTO entry, Long spellId) {
            return spellId != null && !stored(entry.getClassId()).contains(spellId);
        }

        boolean addsTo(ClassEntryDraftDTO entry) {
            return entry.getSpellIds() != null && entry.getSpellIds().stream().anyMatch(id -> isNew(entry, id));
        }
    }

    // Two statements at most (the stored rows, the added spells); none for a
    // draft without spell lists.
    private DraftSpells draftSpells(Character character, CharacterDraftDTO draft) {
        Map<Long, Set<Long>> storedByClassId = new HashMap<>();
        Map<Long, Spell> spells = new HashMap<>();
        DraftSpells result = new DraftSpells(storedByClassId, spells);
        if (draft.getClasses().stream().allMatch(entry -> entry.getSpellIds() == null)) {
            return result;
        }
        List<CharacterSpell> rows = character.getId() == null ? List.of()
                : characterSpellRepository.findByCharacterIdWithSpells(character.getId());
        rows.forEach(row -> spells.put(row.getSpell().getId(), row.getSpell()));
        Set<Long> added = new HashSet<>();
        for (ClassEntryDraftDTO entry : draft.getClasses()) {
            if (entry.getSpellIds() == null) {
                continue;
            }
            storedByClassId.put(entry.getClassId(), ClassSpellDraftRules.storedChosen(rows, entry.getClassId()));
            entry.getSpellIds().stream().filter(id -> result.isNew(entry, id)).forEach(added::add);
        }
        if (!added.isEmpty()) {
            spellRepository.findAllById(added).forEach(spell -> spells.put(spell.getId(), spell));
        }
        return result;
    }

    // B3b check 6 (T7): too many cantrips or spells, on the character's own
    // class entry after the draft is applied -- its number can depend on the
    // derived ability score and on the entry's imported spellcasting row. T9:
    // an entry the draft adds nothing to is not counted, so being over the
    // number through stored spells never blocks.
    private List<DraftFieldErrorDTO> spellCountErrors(Character character, CharacterDraftDTO draft,
                                                      DraftSpells draftSpells) {
        List<DraftFieldErrorDTO> errors = new ArrayList<>();
        List<ClassEntryDraftDTO> entries = draft.getClasses();
        DerivedSheet sheet = null;
        for (int i = 0; i < entries.size(); i++) {
            ClassEntryDraftDTO entry = entries.get(i);
            if (!draftSpells.addsTo(entry)) {
                continue;
            }
            if (sheet == null) {
                sheet = sheetCalculator.derive(character);
            }
            ClassSpellRules.Limits limits = classSpellRules.limits(sheet, linkedEntry(character, entry.getClassId()));
            errors.addAll(ClassSpellDraftRules.countProblems(i, entry.getSpellIds(),
                    draftSpells.stored(entry.getClassId()), draftSpells.spells(), limits.cantrips(), limits.spells()));
        }
        return errors;
    }

    // The character's entry of a class the draft names: reconcileClasses
    // leaves exactly one.
    private static Class linkedEntry(Character character, Long classId) {
        return character.getClasses().stream()
                .filter(entry -> entry.getLinkedClass() != null && classId.equals(entry.getLinkedClass().getId()))
                .findFirst().orElseThrow();
    }

    // B3b save: per class entry that sends a list, its CHOSEN rows (switched
    // on, linked to that entry; T3) follow the list. A listed spell without a
    // row of the entry gets one, a listed switched-off row of the entry is
    // switched on (the unique key allows no second row), a chosen row the
    // list does not name is deleted. A row that stays is not touched, so it
    // keeps its id and its change trail. Never touched (T4, T13): entries
    // without a list, rows without a class entry, rows of unlinked entries,
    // switched-off rows the list does not name.
    private void applyChosenSpells(Character character, CharacterDraftDTO draft, Long userId) {
        if (draft.getClasses().stream().allMatch(entry -> entry.getSpellIds() == null)) {
            return;
        }
        // New class entries get their ids, and the rows of dropped entries
        // (reconcileClasses) are gone before the remaining ones are read.
        characterRepository.flush();
        List<CharacterSpell> rows = characterSpellRepository.findByCharacterIdWithSpells(character.getId());
        Instant now = Instant.now();
        for (ClassEntryDraftDTO entryDraft : draft.getClasses()) {
            if (entryDraft.getSpellIds() == null) {
                continue;
            }
            Class entry = linkedEntry(character, entryDraft.getClassId());
            Map<Long, CharacterSpell> own = new HashMap<>();
            for (CharacterSpell row : rows) {
                if (row.getCharacterClass() != null && entry.getId().equals(row.getCharacterClass().getId())) {
                    own.put(row.getSpell().getId(), row);
                }
            }
            Set<Long> listed = new LinkedHashSet<>(entryDraft.getSpellIds());
            for (CharacterSpell row : own.values()) {
                if (row.isPrepared() && !listed.contains(row.getSpell().getId())) {
                    characterSpellRepository.delete(row);
                }
            }
            for (Long spellId : listed) {
                CharacterSpell row = own.get(spellId);
                if (row != null && row.isPrepared()) {
                    continue;
                }
                if (row == null) {
                    // A spell kept from a dropped second entry of this class
                    // also lands here: it moves to the entry that stays.
                    row = new CharacterSpell(null, character, spellRepository.getReferenceById(spellId), true, true);
                    row.setCharacterClass(entry);
                } else {
                    row.setPrepared(true);
                }
                row.setLastModifiedBy(userId);
                row.setLastModifiedAt(now);
                characterSpellRepository.save(row);
            }
        }
    }

    // Removes one "Imported adjustment" row. Ids are per table, hence the kind.
    // Only rows that are adjustments qualify: the player's own MANUAL rows are
    // never deleted here.
    @Transactional
    public ResponseEntity<?> deleteAdjustment(Long campaignId, Long userId, Long characterId, String kind,
                                              Long modificationId) {
        Object accessOrError = characterInventoryService.findCharacterForUpdate(campaignId, characterId);
        if (accessOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        CharacterInventoryService.CharacterAccess access = (CharacterInventoryService.CharacterAccess) accessOrError;
        if (!access.isOwner(userId) && !access.isDm(userId)) {
            return CharacterInventoryService.forbidden(EDIT_FORBIDDEN);
        }
        Character character = access.character();
        Predicate<Modification> match = m -> modificationId != null && modificationId.equals(m.getId())
                && ImportAdjustmentService.isAdjustment(m);
        boolean removed;
        switch (kind == null ? "" : kind) {
            case "VALUE" -> removed = character.getValueModifications().removeIf(match);
            case "SAVE" -> removed = character.getSavingThrowModifications().removeIf(match);
            case "SKILL" -> {
                removed = false;
                for (CharacterSkill skill : character.getSkills()) {
                    removed |= skill.getModifications().removeIf(match);
                }
            }
            case "SPEED" -> {
                removed = false;
                for (SpeedEntry entry : character.getSpeeds()) {
                    removed |= entry.getModifications().removeIf(match);
                }
            }
            case "SENSE" -> {
                removed = false;
                for (SenseEntry entry : character.getSenses()) {
                    removed |= entry.getModifications().removeIf(match);
                }
            }
            default -> {
                return CharacterInventoryService.badRequest(KIND_MESSAGE);
            }
        }
        if (!removed) {
            return ResponseEntity.notFound().build();
        }
        characterRepository.save(character);
        return ResponseEntity.ok(toEditorDto(character));
    }

    // Part C2: the link and its replacements. Without a link the rows are never loaded.
    private static BackgroundDraftDTO backgroundDraft(Character c) {
        BackgroundDraftDTO dto = new BackgroundDraftDTO();
        if (c.getLinkedBackground() == null) {
            return dto;
        }
        dto.setBackgroundId(c.getLinkedBackground().getId());
        dto.setReplacements(c.getBackgroundReplacements().stream().map(row -> {
            BackgroundReplacementDTO replacement = new BackgroundReplacementDTO();
            replacement.setReplacedSkillId(row.getReplacedSkill() == null ? null : row.getReplacedSkill().getId());
            replacement.setReplacedTool(row.getReplacedTool());
            replacement.setReplacementSkillId(row.getReplacementSkill() == null ? null : row.getReplacementSkill().getId());
            replacement.setReplacementTool(row.getReplacementTool());
            return replacement;
        }).toList());
        return dto;
    }

    private CharacterEditorDTO toEditorDto(Character c) {
        CharacterEditorDTO dto = new CharacterEditorDTO();
        dto.setId(c.getId());
        dto.setCampaignId(c.getCampaignId());
        dto.setOwnerId(c.getOwnerId());
        dto.setName(c.getName());
        dto.setAge(c.getAge());
        dto.setFaith(c.getFaith());
        dto.setHair(c.getHair());
        dto.setSkin(c.getSkin());
        dto.setEyes(c.getEyes());
        dto.setHeight(c.getHeight());
        dto.setWeight(c.getWeight());
        dto.setGender(c.getGender());
        dto.setAlignment(c.getAlignment());
        dto.setAbilities(baseScores(c));
        List<Class> linked = c.getClasses().stream().filter(e -> e.getLinkedClass() != null)
                .sorted(Comparator.comparing((Class e) -> !e.isFirstClass())
                        .thenComparing(Class::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        // B3b: one statement, the rows with their spell and class entry.
        List<CharacterSpell> spellRows = c.getId() == null ? List.of()
                : characterSpellRepository.findByCharacterIdWithSpells(c.getId());
        Map<Long, Ability> spellcastingAbilities = new LinkedHashMap<>();
        dto.setClasses(linked.stream().map(e -> {
            ClassEntryDraftDTO d = new ClassEntryDraftDTO();
            d.setClassId(e.getLinkedClass().getId());
            d.setLevel(e.getLevel());
            d.setSubclassId(e.getLinkedSubclass() == null ? null : e.getLinkedSubclass().getId());
            d.setSpellIds(chosenSpellIds(spellRows, d.getClassId()));
            // P5: the server's one rule; an imported spellcasting row wins.
            Ability ability = SpellcastingAbilities.of(e);
            if (ability != null) {
                spellcastingAbilities.putIfAbsent(d.getClassId(), ability);
            }
            return d;
        }).toList());
        dto.setSpellcastingAbilities(spellcastingAbilities);
        // The same rows the validator's check 3 reads, for the client's mirror.
        dto.setSpellsChosenElsewhere(ClassSpellDraftRules.chosenOutsideLinkedClasses(spellRows));
        dto.setUnlinkedClassNames(c.getClasses().stream().filter(e -> e.getLinkedClass() == null)
                .map(Class::getName).toList());
        dto.setSpeciesId(c.getLinkedSpecies() == null ? null : c.getLinkedSpecies().getId());
        dto.setSize(c.getSize());
        dto.setBackground(backgroundDraft(c));
        dto.setBackgroundText(c.getBackground());
        dto.setBackgroundsWithGold(c.getGoldBackgroundIds().stream().sorted().toList());
        dto.setAdjustments(adjustmentRows(c));
        dto.setPicks(pickDrafts(c));
        dto.setProficientSkillIds(CharacterChoices.proficientBaseline(c).stream().sorted().toList());
        dto.setImported(c.isImported());
        dto.setFeatScoreIncreases(ActiveFeatureResolver.featScoreIncreases(c.getFeats()).stream()
                .map(i -> new FeatScoreIncreaseDTO(i.source().sourceName(), i.ability(), i.amount()))
                .toList());
        dto.setFeats(c.getFeats().stream()
                .sorted(Comparator.comparingInt(CharacterFeat::getPosition))
                .map(row -> editorFeat(c, row)).toList());
        dto.setStoredProficiencies(new StoredProficienciesDTO(names(c.getArmorProficiencies()),
                names(c.getWeaponProficiencies()), names(c.getToolProficiencies())));
        dto.setImportedSpellcasting(c.getClasses().stream()
                .anyMatch(e -> e.getSpellcasting() != null && !e.getSpellcasting().isEmpty()));
        dto.setUnlinkedClassLevels(c.getClasses().stream()
                .filter(e -> e.getLinkedClass() == null && e.getLevel() != null)
                .mapToInt(Class::getLevel).sum());
        dto.setManualScoreBonuses(manualScoreBonuses(c));
        return dto;
    }

    // B3b T3/P8: the stored chosen spells of the entry linked to this class
    // (the editor's baseline for "existing"), by spell level, then name, then
    // id. Switched-off rows, rows without a class and rows of unlinked entries
    // are not the editor's (T4).
    private static List<Long> chosenSpellIds(List<CharacterSpell> rows, Long classId) {
        return rows.stream()
                .filter(row -> classId.equals(ClassSpellDraftRules.chosenThroughClassId(row)))
                .map(CharacterSpell::getSpell)
                .sorted(Comparator.comparingInt(Spell::getLevel)
                        .thenComparing(Spell::getName, Comparator.nullsFirst(Comparator.naturalOrder()))
                        .thenComparing(Spell::getId))
                .map(Spell::getId)
                .distinct()
                .toList();
    }

    // B2b: the player's own BONUS rows per score slot, which the server's
    // derived score adds outside the cap; abilities without any are left out.
    private static Map<Ability, Integer> manualScoreBonuses(Character c) {
        Map<Ability, Integer> result = new EnumMap<>(Ability.class);
        if (c.getValueModifications() == null) {
            return result;
        }
        for (Ability ability : Ability.values()) {
            AdjustableValue slot = AdjustableValue.ofScore(ability);
            int sum = c.getValueModifications().stream()
                    .filter(m -> m.getSlot() == slot && m.getType() == ModificationType.BONUS
                            && m.getValue() != null && !ImportAdjustmentService.isAdjustment(m))
                    .mapToInt(m -> m.getValue()).sum();
            if (sum != 0) {
                result.put(ability, sum);
            }
        }
        return result;
    }

    private static List<String> names(Set<? extends Enum<?>> constants) {
        return constants == null ? new ArrayList<>() : constants.stream().map(Enum::name).sorted().toList();
    }

    // B2b: every stored row, attached or not (the editor trims). Picks are
    // grouped per choice like pickDrafts, the draft kinds only (draftKind).
    private EditorFeatDTO editorFeat(Character c, CharacterFeat row) {
        EditorFeatDTO dto = new EditorFeatDTO();
        dto.setId(row.getId());
        dto.setFeatId(row.getFeat() == null ? null : row.getFeat().getId());
        dto.setFeatName(row.getFeatName());
        dto.setChoiceFeatureId(row.getChoiceFeature() == null ? null : row.getChoiceFeature().getId());
        if (row.getFeat() == null) {
            return dto;
        }
        Map<Long, Feature> choices = choicesById(row.getFeat());
        Map<Long, PickDraftDTO> byFeature = new LinkedHashMap<>();
        for (CharacterFeatPick pick : row.getPicks()) {
            if (!draftKind(pick, choices)) {
                continue;
            }
            PickDraftDTO draft = byFeature.computeIfAbsent(pick.getSelectionFeature().getId(), id -> {
                PickDraftDTO created = new PickDraftDTO();
                created.setFeatureId(id);
                return created;
            });
            if (pick.getOptionFeature() != null) {
                draft.getOptionIds().add(pick.getOptionFeature().getId());
            } else if (pick.getProficiencyValue() != null) {
                draft.getValues().add(pick.getProficiencyValue());
            } else if (pick.getSkillDefinition() != null) {
                draft.getSkillIds().add(pick.getSkillDefinition().getId());
            } else if (pick.getSpell() != null) {
                draft.getSpellIds().add(pick.getSpell().getId());
            } else {
                draft.getAbilities().add(pick.getAbility().name());
            }
        }
        dto.setPicks(new ArrayList<>(byFeature.values()));
        dto.setUnmetPrerequisites(FeatPrerequisites.unmet(row.getFeat(),
                FeatPrerequisites.derivedState(c, row, sheetCalculator)));
        return dto;
    }

    // B2b P7 / B3a P6: the pick kinds a draft carries -- options,
    // proficiencies, spells, "+1" abilities and a spellcasting ability picked
    // among several; never the automatic one-ability spellcasting pick (F10).
    private static boolean draftKind(CharacterFeatPick pick, Map<Long, Feature> choices) {
        if (pick.getAbility() == null) {
            return true;
        }
        Feature selection = choices.get(pick.getSelectionFeature().getId());
        return selection != null && (selection.getAbilityPurpose() == AbilityPurpose.SCORE_INCREASE
                || FeatFeatures.isPickedSpellcastingSelection(selection));
    }

    // Every choice of the feat's tree, nested ones included, by id: picks are
    // matched against the loaded tree, so their LAZY references stay proxies.
    private static Map<Long, Feature> choicesById(Feat feat) {
        Map<Long, Feature> result = new HashMap<>();
        for (Feature part : feat.getFeatures()) {
            collectChoices(part, result);
        }
        return result;
    }

    private static void collectChoices(Feature feature, Map<Long, Feature> result) {
        if (feature.getKind() == FeatureKind.CHOICE) {
            result.put(feature.getId(), feature);
        }
        for (Feature child : feature.getOptions()) {
            collectChoices(child, result);
        }
    }

    // One entry per choice feature, in the order its first pick was stored.
    private static List<PickDraftDTO> pickDrafts(Character c) {
        Map<Long, PickDraftDTO> byFeature = new LinkedHashMap<>();
        for (CharacterPick pick : c.getPicks()) {
            PickDraftDTO draft = byFeature.computeIfAbsent(pick.getSelectionFeature().getId(), id -> {
                PickDraftDTO created = new PickDraftDTO();
                created.setFeatureId(id);
                return created;
            });
            if (pick.getOptionFeature() != null) {
                draft.getOptionIds().add(pick.getOptionFeature().getId());
            } else if (pick.getProficiencyValue() != null) {
                draft.getValues().add(pick.getProficiencyValue());
            } else if (pick.getSkillDefinition() != null) {
                draft.getSkillIds().add(pick.getSkillDefinition().getId());
            } else if (pick.getAbility() != null) {
                draft.getAbilities().add(pick.getAbility().name());
            } else if (pick.getSpell() != null) {
                draft.getSpellIds().add(pick.getSpell().getId());
            }
        }
        return new ArrayList<>(byFeature.values());
    }

    private static Map<Ability, Integer> baseScores(Character c) {
        Map<Ability, Integer> abilities = new EnumMap<>(Ability.class);
        abilities.put(Ability.STR, c.getStrength());
        abilities.put(Ability.DEX, c.getDexterity());
        abilities.put(Ability.CON, c.getConstitution());
        abilities.put(Ability.INT, c.getIntelligence());
        abilities.put(Ability.WIS, c.getWisdom());
        abilities.put(Ability.CHA, c.getCharisma());
        return abilities;
    }

    private static List<ImportAdjustmentRowDTO> adjustmentRows(Character c) {
        List<ImportAdjustmentRowDTO> rows = new ArrayList<>();
        for (CharacterValueModification m : c.getValueModifications()) {
            addRow(rows, "VALUE", m, m.getSlot().name());
        }
        for (SavingThrowModification m : c.getSavingThrowModifications()) {
            addRow(rows, "SAVE", m, m.getAbility().name());
        }
        for (CharacterSkill skill : c.getSkills()) {
            for (SkillModification m : skill.getModifications()) {
                addRow(rows, "SKILL", m, skill.getSkillDefinition().getName());
            }
        }
        for (SpeedEntry entry : c.getSpeeds()) {
            for (SpeedModification m : entry.getModifications()) {
                addRow(rows, "SPEED", m, entry.getType().name());
            }
        }
        for (SenseEntry entry : c.getSenses()) {
            for (SenseModification m : entry.getModifications()) {
                addRow(rows, "SENSE", m, entry.getType().name());
            }
        }
        return rows;
    }

    private static void addRow(List<ImportAdjustmentRowDTO> rows, String kind, Modification m, String target) {
        if (ImportAdjustmentService.isAdjustment(m)) {
            rows.add(new ImportAdjustmentRowDTO(kind, m.getId(), target, m.getValue()));
        }
    }

    // Shared by create and update. Assumes the draft is valid. Returns the feat
    // rows that are new in this save (B2b F5).
    List<NewFeat> applyDraft(Character character, CharacterDraftDTO draft, Long campaignId) {
        // The linker only runs when its inputs changed: re-running it on an
        // identical save would append a duplicate review note (e.g. a
        // spellcasting-ability tie). A fresh character has no linked species.
        boolean relinkSpecies = character.getLinkedSpecies() == null
                || !character.getLinkedSpecies().getId().equals(draft.getSpeciesId())
                || !baseScores(character).equals(new EnumMap<>(draft.getAbilities()));
        character.setName(draft.getName().trim());
        character.setAge(draft.getAge());
        character.setAlignment(draft.getAlignment());
        character.setFaith(draft.getFaith());
        character.setHair(draft.getHair());
        character.setSkin(draft.getSkin());
        character.setEyes(draft.getEyes());
        character.setHeight(draft.getHeight());
        character.setWeight(draft.getWeight());
        character.setGender(draft.getGender());
        character.setStrength(draft.getAbilities().get(Ability.STR));
        character.setDexterity(draft.getAbilities().get(Ability.DEX));
        character.setConstitution(draft.getAbilities().get(Ability.CON));
        character.setIntelligence(draft.getAbilities().get(Ability.INT));
        character.setWisdom(draft.getAbilities().get(Ability.WIS));
        character.setCharisma(draft.getAbilities().get(Ability.CHA));
        reconcileClasses(character, draft.getClasses());
        Species species = speciesRepository.findById(draft.getSpeciesId()).orElseThrow();
        // Size first: the linker flags manual review when the current size is
        // not allowed for the species. Scores are already set (the linker picks
        // the spellcasting ability by the highest score).
        character.setSize(draft.getSize() != null ? draft.getSize()
                : species.getSizes().size() == 1 ? species.getSizes().iterator().next() : null);
        if (relinkSpecies) {
            speciesLinker.link(character, species);
        }
        character.setSpecies(species.getName());
        // Before the picks: they see the new link, and a gone background's picks are out.
        applyBackground(character, draft.getBackground(), campaignId);
        applyPicks(character, draft.getPicks(), draft.isSpellPicks(),
                draft.getBackground() == null ? unnamedBackgroundChoices(character, draft.getPicks()) : Set.of());
        return applyFeats(character, draft.getFeats(), campaignId, draft.isSpellPicks());
    }

    // Part C2 P1/P2/W4: the link, the text and the replacements follow a sent
    // background; absent leaves them alone. On a switch or a clear the old
    // background's picks go even when the draft's picks are null. A character
    // never linked keeps its PDF text.
    private void applyBackground(Character character, BackgroundDraftDTO draft, Long campaignId) {
        if (draft == null) {
            return;
        }
        Background stored = character.getLinkedBackground();
        if (stored == null && draft.getBackgroundId() == null) {
            return;
        }
        Background next = draft.getBackgroundId() == null ? null
                : backgroundCatalog.findVisible(campaignId, draft.getBackgroundId()).orElseThrow();
        if (stored != null && (next == null || !stored.getId().equals(next.getId()))) {
            Set<Long> gone = featureIds(stored);
            character.getPicks().removeIf(pick -> gone.contains(pick.getSelectionFeature().getId()));
        }
        character.setLinkedBackground(next);
        character.setBackground(next == null ? null : next.getName());
        applyReplacements(character, next == null ? List.of() : BackgroundDraftRules.replacements(draft));
    }

    private record ReplacementKey(Long replacedSkillId, String replacedTool, Long replacementSkillId,
                                  String replacementTool) {
        static ReplacementKey of(BackgroundReplacementDTO row) {
            return new ReplacementKey(row.getReplacedSkillId(), row.getReplacedTool(), row.getReplacementSkillId(),
                    row.getReplacementTool());
        }

        static ReplacementKey of(CharacterBackgroundReplacement row) {
            return new ReplacementKey(row.getReplacedSkill() == null ? null : row.getReplacedSkill().getId(),
                    row.getReplacedTool(), row.getReplacementSkill() == null ? null : row.getReplacementSkill().getId(),
                    row.getReplacementTool());
        }
    }

    // An unchanged list keeps its rows; a changed one is replaced as a whole.
    private void applyReplacements(Character character, List<BackgroundReplacementDTO> drafts) {
        List<CharacterBackgroundReplacement> rows = character.getBackgroundReplacements();
        if (rows.stream().map(ReplacementKey::of).toList().equals(drafts.stream().map(ReplacementKey::of).toList())) {
            return;
        }
        rows.clear();
        for (BackgroundReplacementDTO draft : drafts) {
            CharacterBackgroundReplacement row = new CharacterBackgroundReplacement();
            row.setCharacter(character);
            row.setReplacedTool(draft.getReplacedTool());
            row.setReplacementTool(draft.getReplacementTool());
            if (draft.getReplacedSkillId() != null) {
                row.setReplacedSkill(skillDefinitionRepository.findById(draft.getReplacedSkillId()).orElseThrow());
                SkillDefinition skill = skillDefinitionRepository.findById(draft.getReplacementSkillId()).orElseThrow();
                row.setReplacementSkill(skill);
                // The grant lands on a skill row, as for a picked skill (P9).
                ensureSkillRow(character, skill);
            }
            rows.add(row);
        }
    }

    // P8: an older client knows nothing of a background's choices. With
    // background absent, the stored link's choices its picks do not name stay.
    private static Set<Long> unnamedBackgroundChoices(Character character, List<PickDraftDTO> drafts) {
        if (drafts == null || character.getLinkedBackground() == null) {
            return Set.of();
        }
        Set<Long> ids = featureIds(character.getLinkedBackground());
        drafts.stream().filter(java.util.Objects::nonNull).map(PickDraftDTO::getFeatureId).forEach(ids::remove);
        return ids;
    }

    // Every feature of the background's tree.
    private static Set<Long> featureIds(Background background) {
        Set<Long> ids = new HashSet<>();
        background.getFeatures().forEach(feature -> collectFeatureIds(feature, ids));
        return ids;
    }

    private static void collectFeatureIds(Feature feature, Set<Long> ids) {
        ids.add(feature.getId());
        feature.getOptions().forEach(option -> collectFeatureIds(option, ids));
    }

    // Owner rulings: items and gold come only with the Finish that sets or
    // changes the background, and only on a native character (an imported one's
    // inventory is never touched); the gold only the first time the character
    // takes that background. A switch or a clear removes what is left of
    // the old rows and keeps all coins. Runs after every check, so a rejected
    // save never gets here. linkedBefore: the stored link before applyDraft.
    private void applyBackgroundItems(Character character, CharacterDraftDTO draft, Long linkedBefore) {
        BackgroundDraftDTO background = draft.getBackground();
        if (background == null || character.isImported()
                || java.util.Objects.equals(linkedBefore, background.getBackgroundId())) {
            return;
        }
        if (linkedBefore != null) {
            inventoryItemRepository.deleteAll(inventoryItemRepository.findByCharacterIdAndFromBackgroundTrue(character.getId()));
        }
        Background linked = character.getLinkedBackground();
        if (linked == null) {
            return;
        }
        List<BackgroundEquipment> rows = linked.getEquipment();
        for (int i = 0; i < rows.size(); i++) {
            BackgroundEquipment row = rows.get(i);
            Long chosen = background.getEquipmentItemIds() == null ? null : background.getEquipmentItemIds().get(i);
            grantItem(character, row, chosen);
        }
        // Owner ruling (V46): the gold only the first time the character takes
        // this background, so switching back and forth cannot farm it.
        if (character.getGoldBackgroundIds().add(linked.getId()) && linked.getGold() > 0) {
            character.setGold((character.getGold() == null ? 0 : character.getGold()) + linked.getGold());
        }
    }

    // P3: a fixed row always grants its item; its entry is null or that item
    // (the validator rejects anything else). A choice row grants what was
    // chosen, nothing when left open. P7: an attunable item gets one row per copy.
    private void grantItem(Character character, BackgroundEquipment row, Long chosen) {
        CatalogItem item;
        if (row.getItems().size() == 1) {
            item = row.getItems().get(0);
        } else if (chosen == null) {
            return;
        } else {
            item = row.getItems().stream().filter(candidate -> chosen.equals(candidate.getId())).findFirst().orElseThrow();
        }
        int copies = item.isAttunable() ? row.getQuantity() : 1;
        int quantity = item.isAttunable() ? 1 : row.getQuantity();
        for (int copy = 0; copy < copies; copy++) {
            InventoryItem entry = InventoryItem.forCharacter(character.getCampaignId(), character.getOwnerId(),
                    character.getId(), item, quantity);
            entry.setFromBackground(true);
            inventoryItemRepository.save(entry);
        }
    }

    // B2b: a feat row that is new in this save -- a new entry, or a stored row
    // whose feat changed -- with its index in the draft's feats.
    record NewFeat(int index, CharacterFeat row) {
    }

    // B2b F13: the stored rows follow the draft's feats. A row no entry names
    // is removed (its picks by orphan removal, its use counters by the
    // database's cascade); a kept row keeps its id. null leaves feats alone.
    private List<NewFeat> applyFeats(Character character, List<FeatDraftDTO> entries, Long campaignId,
                                     boolean spellPicks) {
        List<NewFeat> added = new ArrayList<>();
        if (entries == null) {
            return added;
        }
        Map<Long, CharacterFeat> stored = new HashMap<>();
        character.getFeats().stream().filter(row -> row.getId() != null)
                .forEach(row -> stored.put(row.getId(), row));
        Set<Long> named = new HashSet<>();
        entries.forEach(entry -> named.add(entry.getId()));
        // Before the removal: a new row never reuses a removed row's position.
        int nextPosition = character.getFeats().stream().mapToInt(CharacterFeat::getPosition).max().orElse(-1) + 1;
        character.getFeats().removeIf(row -> !named.contains(row.getId()));
        for (int i = 0; i < entries.size(); i++) {
            FeatDraftDTO entry = entries.get(i);
            Feature choice = entry.getChoiceFeatureId() == null ? null
                    : featureRepository.getReferenceById(entry.getChoiceFeatureId());
            CharacterFeat row = entry.getId() == null ? null : stored.get(entry.getId());
            boolean fresh = true;
            if (row == null) {
                Feat feat = featCatalog.findVisible(campaignId, entry.getFeatId()).orElseThrow();
                row = new CharacterFeat(null, character, feat.getName(), feat, nextPosition++);
                character.getFeats().add(row);
                added.add(new NewFeat(i, row));
            } else if (entry.getFeatId() != null && !entry.getFeatId().equals(row.getFeat().getId())) {
                // Another feat on the same row: its picks belonged to the old one.
                Feat feat = featCatalog.findVisible(campaignId, entry.getFeatId()).orElseThrow();
                row.setFeat(feat);
                row.setFeatName(feat.getName());
                row.getPicks().clear();
                added.add(new NewFeat(i, row));
            } else {
                fresh = false;
            }
            row.setChoiceFeature(choice);
            // picks null leaves a kept row's picks alone ([] clears them); on a
            // new row it is [].
            if (row.getFeat() != null && (fresh || entry.getPicks() != null)) {
                applyFeatPicks(character, row, entry.getPicks(), spellPicks);
            }
        }
        return added;
    }

    // B2b P7 / B3a P6: the entry's picks replace the row's (unchanged ones
    // keep their rows; an ability list per choice is replaced as a whole when
    // it changed, as in applyAbilityPicks). Only the automatic one-ability
    // spellcasting pick is left alone unless its choice is no longer active;
    // F10 then fills a spellcasting ability with one option.
    //
    // spellPicks false (a client built before B3a): a stored spell pick, and a
    // stored spellcasting ability picked among several, also stays when the
    // entry names no pick of that kind for its choice -- until that choice is
    // no longer active.
    private void applyFeatPicks(Character character, CharacterFeat row, List<PickDraftDTO> drafts,
                                boolean spellPicks) {
        Map<Long, Feature> choices = choicesById(row.getFeat());
        Set<PickKey> wanted = new LinkedHashSet<>();
        Set<Long> spellChoices = new HashSet<>();
        Map<Long, List<Ability>> wantedAbilities = new LinkedHashMap<>();
        for (PickDraftDTO draft : nullSafe(drafts)) {
            if (draft == null || draft.getFeatureId() == null) {
                continue;   // the validator ignores these too (PickIndex)
            }
            wanted.addAll(PickKey.of(draft));
            if (!nullSafe(draft.getSpellIds()).isEmpty()) {
                spellChoices.add(draft.getFeatureId());
            }
            for (String name : nullSafe(draft.getAbilities())) {
                if (name != null) {
                    wantedAbilities.computeIfAbsent(draft.getFeatureId(), id -> new ArrayList<>())
                            .add(Ability.valueOf(name));   // safe: the validator rejected unknown names
                }
            }
        }
        Map<Long, List<Ability>> storedAbilities = new LinkedHashMap<>();
        for (CharacterFeatPick pick : row.getPicks()) {   // the collection is in id order
            if (pick.getAbility() != null && draftKind(pick, choices)) {
                storedAbilities.computeIfAbsent(pick.getSelectionFeature().getId(), id -> new ArrayList<>())
                        .add(pick.getAbility());
            }
        }
        row.getPicks().removeIf(pick -> {
            if (!draftKind(pick, choices)) {
                return false;
            }
            Long selectionId = pick.getSelectionFeature().getId();
            if (pick.getAbility() != null) {
                if (!spellPicks && !wantedAbilities.containsKey(selectionId)
                        && FeatFeatures.isPickedSpellcastingSelection(choices.get(selectionId))) {
                    return false;
                }
                return !storedAbilities.get(selectionId).equals(wantedAbilities.get(selectionId));
            }
            if (!spellPicks && pick.getSpell() != null && !spellChoices.contains(selectionId)) {
                return false;
            }
            return !wanted.contains(PickKey.of(pick));
        });
        Set<PickKey> kept = new HashSet<>();
        row.getPicks().stream().filter(pick -> pick.getAbility() == null)
                .forEach(pick -> kept.add(PickKey.of(pick)));
        for (PickKey key : wanted) {
            if (kept.contains(key)) {
                continue;
            }
            Feature selection = featureRepository.getReferenceById(key.selectionId());
            if (key.optionId() != null) {
                row.getPicks().add(CharacterFeatPick.option(row, selection,
                        featureRepository.getReferenceById(key.optionId())));
            } else if (key.value() != null) {
                row.getPicks().add(CharacterFeatPick.value(row, selection, key.value()));
            } else if (key.spellId() != null) {
                row.getPicks().add(CharacterFeatPick.spell(row, selection,
                        spellRepository.getReferenceById(key.spellId())));
            } else {
                SkillDefinition skill = skillDefinitionRepository.findById(key.skillId()).orElseThrow();
                row.getPicks().add(CharacterFeatPick.skill(row, selection, skill));
                ensureSkillRow(character, skill);
            }
        }
        wantedAbilities.forEach((selectionId, abilities) -> {
            if (!abilities.equals(storedAbilities.get(selectionId))) {
                Feature selection = featureRepository.getReferenceById(selectionId);
                abilities.forEach(ability -> row.getPicks().add(CharacterFeatPick.ability(row, selection, ability)));
            }
        });

        List<Feature> active = FeatFeatures.activeSelections(row);
        Set<Long> activeIds = new HashSet<>();
        active.forEach(selection -> activeIds.add(selection.getId()));
        row.getPicks().removeIf(pick -> !activeIds.contains(pick.getSelectionFeature().getId()));
        // F10: a spellcasting ability with exactly one allowed ability.
        for (Feature selection : active) {
            if (FeatFeatures.isSpellcastingSelection(selection) && selection.getSelectionAbilities().size() == 1
                    && row.getPicks().stream()
                            .noneMatch(pick -> selection.getId().equals(pick.getSelectionFeature().getId()))) {
                row.getPicks().add(CharacterFeatPick.ability(row, selection,
                        selection.getSelectionAbilities().iterator().next()));
            }
        }
    }

    // B2b P1: one error per new row whose prerequisites the derived character
    // (without that row's own effects) doesn't meet.
    private List<DraftFieldErrorDTO> newFeatPrerequisiteErrors(Character character, List<NewFeat> newRows) {
        List<DraftFieldErrorDTO> errors = new ArrayList<>();
        for (NewFeat added : newRows) {
            if (!FeatPrerequisites.unmet(added.row().getFeat(),
                    FeatPrerequisites.derivedState(character, added.row(), sheetCalculator)).isEmpty()) {
                errors.add(new DraftFieldErrorDTO("FEATS", "feats[" + added.index() + "]",
                        "You don't meet this feat's prerequisites."));
            }
        }
        return errors;
    }

    // One pick that is no ability: an option, a proficiency value, a skill or
    // (B3a) a spell of a choice. Only the spell's id is read (a CharacterPick's
    // spell is a lazy proxy; a CharacterFeatPick's is loaded with the pick).
    private record PickKey(Long selectionId, Long optionId, String value, Long skillId, Long spellId) {
        static PickKey of(CharacterPick pick) {
            return new PickKey(pick.getSelectionFeature().getId(),
                    pick.getOptionFeature() == null ? null : pick.getOptionFeature().getId(),
                    pick.getProficiencyValue(),
                    pick.getSkillDefinition() == null ? null : pick.getSkillDefinition().getId(),
                    pick.getSpell() == null ? null : pick.getSpell().getId());
        }

        static PickKey of(CharacterFeatPick pick) {
            return new PickKey(pick.getSelectionFeature().getId(),
                    pick.getOptionFeature() == null ? null : pick.getOptionFeature().getId(),
                    pick.getProficiencyValue(),
                    pick.getSkillDefinition() == null ? null : pick.getSkillDefinition().getId(),
                    pick.getSpell() == null ? null : pick.getSpell().getId());
        }

        // The keys a draft entry asks for, in the order options, values, skills, spells.
        static List<PickKey> of(PickDraftDTO draft) {
            Long selectionId = draft.getFeatureId();
            List<PickKey> keys = new ArrayList<>();
            nullSafe(draft.getOptionIds()).forEach(id -> keys.add(new PickKey(selectionId, id, null, null, null)));
            nullSafe(draft.getValues()).forEach(value -> keys.add(new PickKey(selectionId, null, value, null, null)));
            nullSafe(draft.getSkillIds()).forEach(id -> keys.add(new PickKey(selectionId, null, null, id, null)));
            nullSafe(draft.getSpellIds()).forEach(id -> keys.add(new PickKey(selectionId, null, null, null, id)));
            return keys;
        }
    }

    // B3/B11: the draft's picks replace the stored ones, spell picks (B3a)
    // included. Rows that stay keep their id (pick order = id order); P6: null
    // leaves them alone.
    //
    // spellPicks false (a client built before B3a, which sends neither): a
    // stored spell pick, and a stored spellcasting ability picked among
    // several, also stays when the draft names no pick of that kind for its
    // choice -- unless that choice is no longer open on the saved character
    // (level lowered, option unpicked, class or species gone).
    //
    // keptChoices (Part C2 P8): choices whose stored picks stay, unnamed.
    private void applyPicks(Character character, List<PickDraftDTO> drafts, boolean spellPicks, Set<Long> keptChoices) {
        if (drafts == null) {
            return;
        }
        Set<PickKey> wanted = new LinkedHashSet<>();
        Set<Long> spellChoices = new HashSet<>();
        for (PickDraftDTO draft : drafts) {
            if (draft == null || draft.getFeatureId() == null) {
                continue;   // the validator ignores these too (PickIndex)
            }
            wanted.addAll(PickKey.of(draft));
            if (!nullSafe(draft.getSpellIds()).isEmpty()) {
                spellChoices.add(draft.getFeatureId());
            }
        }
        character.getPicks().removeIf(pick -> pick.getAbility() == null && !wanted.contains(PickKey.of(pick))
                && !keptChoices.contains(pick.getSelectionFeature().getId())
                && (spellPicks || pick.getSpell() == null
                        || spellChoices.contains(pick.getSelectionFeature().getId())));
        Set<PickKey> stored = new HashSet<>();
        character.getPicks().stream().filter(pick -> pick.getAbility() == null)
                .forEach(pick -> stored.add(PickKey.of(pick)));
        for (PickKey key : wanted) {
            if (stored.contains(key)) {
                continue;
            }
            Feature selection = featureRepository.getReferenceById(key.selectionId());
            if (key.optionId() != null) {
                character.getPicks().add(CharacterPick.option(character, selection,
                        featureRepository.getReferenceById(key.optionId())));
            } else if (key.value() != null) {
                character.getPicks().add(CharacterPick.value(character, selection, key.value()));
            } else if (key.spellId() != null) {
                character.getPicks().add(CharacterPick.spell(character, selection,
                        spellRepository.getReferenceById(key.spellId())));
            } else {
                SkillDefinition skill = skillDefinitionRepository.findById(key.skillId()).orElseThrow();
                character.getPicks().add(CharacterPick.skill(character, selection, skill));
                ensureSkillRow(character, skill);
            }
        }
        // Only a draft without the flag can keep unnamed picks: the choice walk
        // is skipped with it, and for a character with no pick of those kinds.
        boolean keeps = !spellPicks && character.getPicks().stream()
                .anyMatch(pick -> pick.getSpell() != null || pick.getAbility() != null);
        Map<Long, Feature> open = keeps ? openChoices(character) : Map.of();
        if (keeps) {
            character.getPicks().removeIf(pick -> pick.getSpell() != null
                    && !open.containsKey(pick.getSelectionFeature().getId()));
        }
        applyAbilityPicks(character, drafts, open, keptChoices);
    }

    // The open choices of the character as it stands (classes, species and
    // option picks already applied), by id.
    private static Map<Long, Feature> openChoices(Character character) {
        List<Class> entries = character.getClasses();
        Map<Long, Feature> open = new HashMap<>();
        CharacterChoices.open(CharacterChoices.sources(entries, character.getLinkedSpecies(),
                        character.getLinkedBackground(), ActiveFeatureResolver.totalLevel(entries)),
                        PickIndex.of(character.getPicks()))
                .forEach(choice -> open.putIfAbsent(choice.selection().getId(), choice.selection()));
        return open;
    }

    // P9: a picked skill gets a skill row when the character has none.
    private static void ensureSkillRow(Character character, SkillDefinition skill) {
        if (character.getSkills().stream()
                .noneMatch(row -> row.getSkillDefinition() != null
                        && skill.getId().equals(row.getSkillDefinition().getId()))) {
            addSkillRow(character, skill);
        }
    }

    // B2a P9: ability picks are a list per choice (repeats allowed). An unchanged
    // list keeps its rows; a changed one is replaced as a whole, in order.
    // keptWhenUnnamed: the open choices of a draft without the spellPicks flag
    // (empty with it) -- a picked spellcasting ability of one of them stays
    // when the draft names no ability for it.
    private void applyAbilityPicks(Character character, List<PickDraftDTO> drafts,
                                   Map<Long, Feature> keptWhenUnnamed, Set<Long> keptChoices) {
        Map<Long, List<Ability>> wantedAbilities = new LinkedHashMap<>();
        for (PickDraftDTO draft : drafts) {
            if (draft == null || draft.getFeatureId() == null) {
                continue;
            }
            for (String name : nullSafe(draft.getAbilities())) {
                if (name != null) {   // the validator ignores these too (PickIndex)
                    wantedAbilities.computeIfAbsent(draft.getFeatureId(), id -> new ArrayList<>())
                            .add(Ability.valueOf(name));   // safe: the validator rejected unknown names
                }
            }
        }
        Map<Long, List<Ability>> storedAbilities = new LinkedHashMap<>();
        for (CharacterPick pick : character.getPicks()) {   // the collection is in id order
            if (pick.getAbility() != null) {
                storedAbilities.computeIfAbsent(pick.getSelectionFeature().getId(), id -> new ArrayList<>())
                        .add(pick.getAbility());
            }
        }
        character.getPicks().removeIf(pick -> {
            if (pick.getAbility() == null) {
                return false;
            }
            Long selectionId = pick.getSelectionFeature().getId();
            if (keptChoices.contains(selectionId)) {
                return false;
            }
            Feature open = keptWhenUnnamed.get(selectionId);
            if (open != null && !wantedAbilities.containsKey(selectionId)
                    && FeatFeatures.isPickedSpellcastingSelection(open)) {
                return false;
            }
            return !storedAbilities.get(selectionId).equals(wantedAbilities.get(selectionId));
        });
        wantedAbilities.forEach((selectionId, abilities) -> {
            if (!abilities.equals(storedAbilities.get(selectionId))) {
                Feature selection = featureRepository.getReferenceById(selectionId);
                abilities.forEach(ability -> character.getPicks().add(CharacterPick.ability(character, selection, ability)));
            }
        });
    }

    private static <T> List<T> nullSafe(List<T> list) {
        return list == null ? List.of() : list;
    }

    // An unproficient row governed by the skill's main ability.
    private static void addSkillRow(Character character, SkillDefinition def) {
        CharacterSkill skill = new CharacterSkill();
        skill.setCharacter(character);
        skill.setSkillDefinition(def);
        skill.setGoverningAbility(def.getMainAbility());
        skill.setProficiency(ProficencyLevel.NONE);
        skill.setDisadvantage(false);
        character.getSkills().add(skill);
    }

    // Keeps the existing entry row of a class that stays (its spell rows
    // survive), adds new ones, and removes only linked entries the draft
    // dropped, deleting their spell rows first. Unlinked entries (PDF imports
    // with no matching class) are never removed. The draft's index 0 is the
    // first class; everything else is not. A kept entry keeps its name and
    // subclassName (an import's verbatim PDF text, shown on the DM link
    // screen); subclassName only changes when a new subclass is linked.
    private void reconcileClasses(Character character, List<ClassEntryDraftDTO> drafts) {
        Map<Long, Class> existing = new HashMap<>();
        for (Class entry : character.getClasses()) {
            if (entry.getLinkedClass() != null) {
                existing.putIfAbsent(entry.getLinkedClass().getId(), entry);
            }
        }
        List<Class> kept = new java.util.ArrayList<>();
        for (int i = 0; i < drafts.size(); i++) {
            ClassEntryDraftDTO d = drafts.get(i);
            CharacterClass cls = characterClassRepository.findById(d.getClassId()).orElseThrow();
            Subclass sub = d.getSubclassId() == null ? null
                    : subclassRepository.findById(d.getSubclassId()).orElseThrow();
            Class entry = existing.get(cls.getId());
            if (entry == null) {
                entry = new Class();
                entry.setCharacter(character);
                entry.setName(cls.getName());
                entry.setSubclassName(sub == null ? null : sub.getName());
                character.getClasses().add(entry);
            } else if (sub != null && (entry.getLinkedSubclass() == null
                    || !sub.getId().equals(entry.getLinkedSubclass().getId()))) {
                entry.setSubclassName(sub.getName());
            }
            entry.setLinkedClass(cls);
            entry.setLevel(d.getLevel());
            entry.setLinkedSubclass(sub);
            entry.setFirstClass(i == 0);
            kept.add(entry);
        }
        List<Class> dropped = character.getClasses().stream()
                .filter(e -> e.getLinkedClass() != null && !kept.contains(e))
                .toList();
        // Before the orphan removal: character_spells.character_class_id is
        // ON DELETE SET NULL, which would leave the rows detached.
        for (Class entry : dropped) {
            if (entry.getId() != null) {
                characterSpellRepository.deleteByCharacterClass_Id(entry.getId());
            }
        }
        character.getClasses().removeAll(dropped);
        for (Class entry : character.getClasses()) {
            if (!kept.contains(entry)) {
                entry.setFirstClass(false);   // an unlinked entry survives but is never first
            }
        }
    }
}
