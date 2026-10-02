package org.wolvitor.CharacterSheet.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.derived.ActiveFeatureResolver;
import org.wolvitor.CharacterSheet.derived.CharacterChoices;
import org.wolvitor.CharacterSheet.entities.CharacterPick;
import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.CharacterSheet.repos.CharacterSpellRepository;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.CharacterSheet.utils.CharacterDtoAssembler;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.FeatureRepository;
import org.wolvitor.Classes.repos.SpeciesRepository;
import org.wolvitor.Classes.repos.SubclassRepository;
import org.wolvitor.Classes.services.SpeciesLinker;
import org.wolvitor.Inventory.services.CharacterInventoryService;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.utils.CampaignAuthUtils;
import org.wolvitor.dtos.CharacterSheet.CharacterDraftDTO;
import org.wolvitor.dtos.CharacterSheet.ClassEntryDraftDTO;
import org.wolvitor.dtos.CharacterSheet.DraftFieldErrorDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ProficencyLevel;

import org.wolvitor.CharacterSheet.entities.SenseEntry;
import org.wolvitor.CharacterSheet.entities.SpeedEntry;
import org.wolvitor.Modifications.entities.CharacterValueModification;
import org.wolvitor.Modifications.entities.Modification;
import org.wolvitor.Modifications.entities.SavingThrowModification;
import org.wolvitor.Modifications.entities.SenseModification;
import org.wolvitor.Modifications.entities.SkillModification;
import org.wolvitor.Modifications.entities.SpeedModification;
import org.wolvitor.dtos.CharacterSheet.CharacterEditorDTO;
import org.wolvitor.dtos.CharacterSheet.FeatScoreIncreaseDTO;
import org.wolvitor.dtos.CharacterSheet.ImportAdjustmentRowDTO;
import org.wolvitor.dtos.CharacterSheet.PickDraftDTO;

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
        applyDraft(character, draft, campaignId);
        Character saved = characterRepository.save(character);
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
        applyDraft(character, draft, campaignId);
        Character saved = characterRepository.save(character);
        return ResponseEntity.ok(characterDtoAssembler.toDto(saved));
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
        dto.setClasses(linked.stream().map(e -> {
            ClassEntryDraftDTO d = new ClassEntryDraftDTO();
            d.setClassId(e.getLinkedClass().getId());
            d.setLevel(e.getLevel());
            d.setSubclassId(e.getLinkedSubclass() == null ? null : e.getLinkedSubclass().getId());
            return d;
        }).toList());
        dto.setUnlinkedClassNames(c.getClasses().stream().filter(e -> e.getLinkedClass() == null)
                .map(Class::getName).toList());
        dto.setSpeciesId(c.getLinkedSpecies() == null ? null : c.getLinkedSpecies().getId());
        dto.setSize(c.getSize());
        dto.setAdjustments(adjustmentRows(c));
        dto.setPicks(pickDrafts(c));
        dto.setProficientSkillIds(CharacterChoices.proficientBaseline(c).stream().sorted().toList());
        dto.setImported(c.isImported());
        dto.setFeatScoreIncreases(ActiveFeatureResolver.featScoreIncreases(c.getFeats()).stream()
                .map(i -> new FeatScoreIncreaseDTO(i.source().sourceName(), i.ability(), i.amount()))
                .toList());
        return dto;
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

    // Shared by create and update. Assumes the draft is valid.
    void applyDraft(Character character, CharacterDraftDTO draft, Long campaignId) {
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
        applyPicks(character, draft.getPicks());
    }

    private record PickKey(Long selectionId, Long optionId, String value, Long skillId) {
        static PickKey of(CharacterPick pick) {
            return new PickKey(pick.getSelectionFeature().getId(),
                    pick.getOptionFeature() == null ? null : pick.getOptionFeature().getId(),
                    pick.getProficiencyValue(),
                    pick.getSkillDefinition() == null ? null : pick.getSkillDefinition().getId());
        }
    }

    // B3/B11: the draft's picks replace the stored ones. Rows that stay keep
    // their id (pick order = id order); P6: null leaves them alone.
    private void applyPicks(Character character, List<PickDraftDTO> drafts) {
        if (drafts == null) {
            return;
        }
        Set<PickKey> wanted = new LinkedHashSet<>();
        for (PickDraftDTO draft : drafts) {
            if (draft == null || draft.getFeatureId() == null) {
                continue;   // the validator ignores these too (PickIndex)
            }
            nullSafe(draft.getOptionIds()).forEach(id -> wanted.add(new PickKey(draft.getFeatureId(), id, null, null)));
            nullSafe(draft.getValues()).forEach(value -> wanted.add(new PickKey(draft.getFeatureId(), null, value, null)));
            nullSafe(draft.getSkillIds()).forEach(id -> wanted.add(new PickKey(draft.getFeatureId(), null, null, id)));
        }
        character.getPicks().removeIf(pick -> pick.getAbility() == null && !wanted.contains(PickKey.of(pick)));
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
            } else {
                SkillDefinition skill = skillDefinitionRepository.findById(key.skillId()).orElseThrow();
                character.getPicks().add(CharacterPick.skill(character, selection, skill));
                if (character.getSkills().stream()
                        .noneMatch(row -> row.getSkillDefinition() != null
                                && skill.getId().equals(row.getSkillDefinition().getId()))) {
                    addSkillRow(character, skill);   // P9
                }
            }
        }
        applyAbilityPicks(character, drafts);
    }

    // B2a P9: ability picks are a list per choice (repeats allowed). An unchanged
    // list keeps its rows; a changed one is replaced as a whole, in order.
    private void applyAbilityPicks(Character character, List<PickDraftDTO> drafts) {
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
        character.getPicks().removeIf(pick -> pick.getAbility() != null
                && !storedAbilities.get(pick.getSelectionFeature().getId())
                        .equals(wantedAbilities.get(pick.getSelectionFeature().getId())));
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
