package org.wolvitor.CharacterSheet.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.CharacterSheet.derived.CharacterChoices;
import org.wolvitor.CharacterSheet.derived.PickIndex;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterSpell;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.repos.CharacterSpellRepository;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.Classes.entities.Background;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.services.BackgroundCatalog;
import org.wolvitor.Classes.services.SpeciesCatalog;
import org.wolvitor.Classes.services.SpeciesFeatures;
import org.wolvitor.Classes.services.SubclassCatalog;
import org.wolvitor.dtos.CharacterSheet.BackgroundDraftDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterDraftDTO;
import org.wolvitor.dtos.CharacterSheet.ClassEntryDraftDTO;
import org.wolvitor.dtos.CharacterSheet.DraftFieldErrorDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.SizeEnum;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

// Validates a whole character draft and reports every problem at once, so the
// editor can mark all bad fields and jump to the first tab with an error. The
// messages are mirrored verbatim by the frontend.
@Component
@RequiredArgsConstructor
public class CharacterDraftValidator {

    private static final String GENERAL = "GENERAL";
    private static final String CLASS = "CLASS";
    private static final String SPECIES = "SPECIES";
    private static final String ABILITIES = "ABILITIES";

    private static final int MAX_TEXT = 255;
    private static final String LEVEL_MESSAGE = "Level must be between 1 and 20.";
    private static final String SCORE_MESSAGE = "Enter a score from 1 to 20.";
    private static final int MAX_IMPORTED_SCORE = 30;

    private final CharacterClassRepository characterClassRepository;
    private final SubclassCatalog subclassCatalog;
    private final SpeciesCatalog speciesCatalog;
    private final CharacterPickValidator pickValidator;
    private final CharacterFeatValidator featValidator;
    private final ClassSpellRules classSpellRules;
    private final SpellChoiceRules spellChoiceRules;
    private final CharacterSpellRepository characterSpellRepository;
    private final BackgroundCatalog backgroundCatalog;
    private final SkillDefinitionRepository skillDefinitionRepository;

    // Create: every score must be 1 to 20.
    @Transactional(readOnly = true)
    public List<DraftFieldErrorDTO> validate(Long campaignId, CharacterDraftDTO draft) {
        return validate(campaignId, draft, Map.of());
    }

    // Update: storedScores are the character's current base scores. An
    // imported score above 20 (up to 30) stays saveable as long as it is
    // unchanged; any other score must still be 1 to 20.
    @Transactional(readOnly = true)
    public List<DraftFieldErrorDTO> validate(Long campaignId, CharacterDraftDTO draft, Map<Ability, Integer> storedScores) {
        return validate(campaignId, draft, storedScores, Set.of());
    }

    // proficientBaseline (P3): the skills the stored character is proficient
    // in whatever the draft says; empty on create.
    @Transactional(readOnly = true)
    public List<DraftFieldErrorDTO> validate(Long campaignId, CharacterDraftDTO draft,
                                             Map<Ability, Integer> storedScores, Set<Long> proficientBaseline) {
        return validate(campaignId, draft, storedScores, proficientBaseline, null);
    }

    // stored (B2b): the character being updated, whose feat rows the draft's
    // feats may name; null on create.
    @Transactional(readOnly = true)
    public List<DraftFieldErrorDTO> validate(Long campaignId, CharacterDraftDTO draft, Map<Ability, Integer> storedScores,
                                             Set<Long> proficientBaseline, Character stored) {
        List<DraftFieldErrorDTO> errors = new ArrayList<>();
        validateGeneral(draft, errors);
        validateClasses(campaignId, draft, errors);
        // Before the pick errors, which also land on the CLASS tab.
        boolean classesValid = errors.stream().noneMatch(e -> CLASS.equals(e.getTab()));
        validateSpecies(campaignId, draft, errors);
        validateAbilities(draft, storedScores == null ? Map.of() : storedScores, errors);
        // Part C2 P1/P8: the draft's background; when absent, the stored link.
        BackgroundDraftDTO backgroundDraft = draft.getBackground();
        Background background = backgroundDraft != null
                ? draftBackground(campaignId, backgroundDraft, errors)
                : stored == null ? null : stored.getLinkedBackground();
        // P6/P7: picks and feats are checked only when sent and only once the sources are valid.
        boolean sourcesValid = errors.stream().noneMatch(e -> CLASS.equals(e.getTab()) || SPECIES.equals(e.getTab())
                || BackgroundDraftRules.TAB.equals(e.getTab()));
        if (backgroundDraft != null && background != null && grantsItems(background, stored)) {
            errors.addAll(BackgroundDraftRules.equipmentProblems(backgroundDraft, background));
        }
        if (sourcesValid && (draft.getPicks() != null || draft.getFeats() != null || backgroundDraft != null)) {
            Species species = speciesCatalog.findVisible(campaignId, draft.getSpeciesId()).orElseThrow();
            List<CharacterChoices.Source> sources = sources(campaignId, draft, species, background);
            PickIndex picks = picks(draft, stored);
            if (backgroundDraft != null && background != null
                    && !BackgroundDraftRules.replacements(backgroundDraft).isEmpty()) {
                errors.addAll(BackgroundDraftRules.problems(backgroundDraft, background, sources, picks,
                        featValidator.backgroundDuplicateSources(campaignId, draft.getFeats(), stored, sources, picks),
                        skillDefinitionRepository.findStandard().stream().map(SkillDefinition::getId)
                                .collect(Collectors.toSet())));
            }
            // B2b: a skill the saved character's feats pick is a proficiency too.
            Set<Long> proficient = new HashSet<>(featValidator.skillPicks(campaignId, draft.getFeats(), stored,
                    sources, picks));
            if (proficientBaseline != null) {
                proficient.addAll(proficientBaseline);
            }
            proficient.addAll(replacementSkills(backgroundDraft, background, stored));
            if (draft.getPicks() != null) {
                errors.addAll(pickValidator.validate(campaignId, sources, features(species.getFeatures()),
                        background == null ? List.of() : features(background.getFeatures()),
                        draft.getPicks(), proficient));
            }
            if (draft.getFeats() != null) {
                errors.addAll(featValidator.validate(campaignId, draft.getFeats(), stored, sources, picks, proficient));
            }
        }
        // B3b: the chosen spells need the class entries to be valid, nothing else.
        if (classesValid) {
            errors.addAll(spellProblems(campaignId, draft, stored));
        }
        return errors;
    }

    // The background the draft names, or null: none, or unknown (reported here).
    private Background draftBackground(Long campaignId, BackgroundDraftDTO backgroundDraft,
                                       List<DraftFieldErrorDTO> errors) {
        if (backgroundDraft.getBackgroundId() == null) {
            return null;
        }
        Optional<Background> found = backgroundCatalog.findVisible(campaignId, backgroundDraft.getBackgroundId());
        if (found.isEmpty()) {
            errors.add(new DraftFieldErrorDTO(BackgroundDraftRules.TAB, "background.backgroundId",
                    BackgroundDraftRules.UNKNOWN_BACKGROUND));
        }
        return found.orElse(null);
    }

    // P3: the equipment list is read only on the Finish that grants items: the
    // background changes, on a native character (owner ruling: imported
    // characters get no items).
    private static boolean grantsItems(Background background, Character stored) {
        if (stored == null) {
            return true;
        }
        Background linked = stored.getLinkedBackground();
        return !stored.isImported() && (linked == null || !background.getId().equals(linked.getId()));
    }

    // The skills the saved character will hold through replacements (P4 counts
    // them while the background is linked): the draft's, or the stored rows
    // when the draft leaves them alone.
    private static Set<Long> replacementSkills(BackgroundDraftDTO backgroundDraft, Background background,
                                               Character stored) {
        if (background == null) {
            return Set.of();
        }
        Set<Long> ids = new HashSet<>();
        if (backgroundDraft != null) {
            BackgroundDraftRules.replacements(backgroundDraft).stream()
                    .filter(row -> row != null && row.getReplacementSkillId() != null)
                    .forEach(row -> ids.add(row.getReplacementSkillId()));
        } else if (stored != null) {
            stored.getBackgroundReplacements().stream()
                    .filter(row -> row.getReplacementSkill() != null)
                    .forEach(row -> ids.add(row.getReplacementSkill().getId()));
        }
        return ids;
    }

    // B3b checks 1 to 5 over the entries that send a spell list (T13: an
    // entry without one is left alone). Only spells that are new to an entry
    // are checked (T9); its stored chosen spells -- none on create -- are
    // matched by the linked class id, as the save matches entries (P7). The
    // count (check 6) needs the saved character's scores and is checked after
    // the draft is applied.
    private List<DraftFieldErrorDTO> spellProblems(Long campaignId, CharacterDraftDTO draft, Character stored) {
        List<ClassEntryDraftDTO> drafts = draft.getClasses();
        if (drafts.stream().allMatch(entry -> entry.getSpellIds() == null)) {
            return List.of();
        }
        // One statement: the rows with their spell and class entry.
        List<CharacterSpell> rows = stored == null || stored.getId() == null ? List.of()
                : characterSpellRepository.findByCharacterIdWithSpells(stored.getId());
        List<ClassSpellDraftRules.EntrySpells> entries = new ArrayList<>();
        Set<Long> newSpellIds = new HashSet<>();
        for (int i = 0; i < drafts.size(); i++) {
            ClassEntryDraftDTO entryDraft = drafts.get(i);
            CharacterClass cls = findClass(campaignId, entryDraft.getClassId());
            Set<Long> storedChosen = ClassSpellDraftRules.storedChosen(rows, cls.getId());
            if (entryDraft.getSpellIds() == null) {
                // Only its name and its stored spells matter: they stay, so
                // another entry can't choose them (T8).
                entries.add(new ClassSpellDraftRules.EntrySpells(i, cls.getName(), cls.getName(), false, Set.of(),
                        0, false, storedChosen, null));
                continue;
            }
            // The entry as the save will leave it; ClassSpellRules reads
            // nothing else of it.
            Class entry = new Class();
            entry.setLinkedClass(cls);
            entry.setLinkedSubclass(findSubclass(campaignId, cls, entryDraft.getSubclassId()).orElse(null));
            entry.setLevel(entryDraft.getLevel());
            ClassSpellRules.Limits limits = classSpellRules.tableLimits(entry);
            // P3: the entry casts at its level, or has spells from before.
            boolean castsOrHasStored = limits.casts() || !storedChosen.isEmpty();
            // An unknown cantrip number (a casting class without budget rows)
            // does not block a cantrip; only a known 0 does.
            boolean hasCantrips = limits.cantrips() == null || limits.cantrips() > 0;
            entries.add(new ClassSpellDraftRules.EntrySpells(i, cls.getName(),
                    classSpellRules.listClass(entry).getName(), castsOrHasStored,
                    castsOrHasStored ? classSpellRules.listSpellIds(campaignId, entry) : Set.of(),
                    limits.maxSpellLevel(), hasCantrips, storedChosen, entryDraft.getSpellIds()));
            entryDraft.getSpellIds().stream().filter(id -> !storedChosen.contains(id)).forEach(newSpellIds::add);
        }
        // One statement for every spell the draft adds (as for spell picks).
        // T8: a chosen spell without a class, or on an entry without a linked
        // class, stays whatever the draft says. (A linked entry the draft
        // drops loses its rows on save, so those do not count.)
        return ClassSpellDraftRules.problems(entries, spellChoiceRules.visibleSpells(campaignId, newSpellIds),
                ClassSpellDraftRules.chosenOutsideLinkedClasses(rows));
    }

    // The subclass of the class's effective set in this campaign, if the id names one.
    private Optional<Subclass> findSubclass(Long campaignId, CharacterClass cls, Long subclassId) {
        if (subclassId == null) {
            return Optional.empty();
        }
        return subclassCatalog.effectiveSet(cls, campaignId).stream()
                .map(SubclassCatalog.EffectiveSubclass::subclass)
                .filter(subclass -> subclassId.equals(subclass.getId()))
                .findFirst();
    }

    // The draft's choice sources, in the order of CharacterChoices.sources:
    // every entry's class and subclass, then the species and the background at
    // the total level.
    // Only called for a draft whose classes and species passed validation.
    private List<CharacterChoices.Source> sources(Long campaignId, CharacterDraftDTO draft, Species species,
                                                  Background background) {
        List<CharacterChoices.Source> result = new ArrayList<>();
        long levelSum = 0;
        List<ClassEntryDraftDTO> entries = draft.getClasses();
        for (int i = 0; i < entries.size(); i++) {
            ClassEntryDraftDTO entry = entries.get(i);
            CharacterClass cls = findClass(campaignId, entry.getClassId());
            int level = entry.getLevel();
            boolean firstClass = i == 0;
            levelSum += level;
            result.add(new CharacterChoices.Source(CharacterChoices.Owner.CLASS, cls.getName(),
                    features(cls.getFeatures()), level, firstClass));
            findSubclass(campaignId, cls, entry.getSubclassId())
                    .ifPresent(subclass -> result.add(new CharacterChoices.Source(CharacterChoices.Owner.CLASS,
                            subclass.getName(), features(subclass.getFeatures()), level, firstClass)));
        }
        result.add(new CharacterChoices.Source(CharacterChoices.Owner.SPECIES, species.getName(),
                features(species.getFeatures()), SpeciesFeatures.totalLevel(levelSum), false));
        if (background != null) {
            result.add(new CharacterChoices.Source(CharacterChoices.Owner.BACKGROUND, background.getName(),
                    features(background.getFeatures()), SpeciesFeatures.totalLevel(levelSum), false));
        }
        return result;
    }

    // The picks the saved character will have: the draft's, or the stored
    // ones when the draft leaves them alone (P6); none on create.
    private static PickIndex picks(CharacterDraftDTO draft, Character stored) {
        if (draft.getPicks() != null) {
            return PickIndex.ofDraft(draft.getPicks());
        }
        return stored == null || stored.getPicks() == null ? PickIndex.EMPTY : PickIndex.of(stored.getPicks());
    }

    private static List<Feature> features(List<Feature> features) {
        return features == null ? List.of() : features;
    }

    // A class the campaign can use: global or its own.
    private CharacterClass findClass(Long campaignId, Long classId) {
        return classId == null ? null
                : characterClassRepository.findById(classId)
                        .filter(c -> c.getCampaignId() == null || c.getCampaignId().equals(campaignId))
                        .orElse(null);
    }

    public static ResponseEntity<?> invalid(List<DraftFieldErrorDTO> errors) {
        return ResponseEntity.badRequest().body(Map.of(
                "message", "The character has " + errors.size() + " problem(s).",
                "fieldErrors", errors));
    }

    private void validateGeneral(CharacterDraftDTO draft, List<DraftFieldErrorDTO> errors) {
        if (draft.getName() == null || draft.getName().isBlank()) {
            errors.add(new DraftFieldErrorDTO(GENERAL, "name", "Name is required."));
        } else {
            checkLength("name", draft.getName().trim(), errors);
        }
        checkLength("age", draft.getAge(), errors);
        checkLength("faith", draft.getFaith(), errors);
        checkLength("hair", draft.getHair(), errors);
        checkLength("skin", draft.getSkin(), errors);
        checkLength("eyes", draft.getEyes(), errors);
        checkLength("height", draft.getHeight(), errors);
        checkLength("weight", draft.getWeight(), errors);
        checkLength("gender", draft.getGender(), errors);
    }

    // The characters columns are varchar(255).
    private static void checkLength(String field, String value, List<DraftFieldErrorDTO> errors) {
        if (value != null && value.length() > MAX_TEXT) {
            errors.add(new DraftFieldErrorDTO(GENERAL, field, "Max 255 characters."));
        }
    }

    private void validateClasses(Long campaignId, CharacterDraftDTO draft, List<DraftFieldErrorDTO> errors) {
        List<ClassEntryDraftDTO> entries = draft.getClasses();
        if (entries == null || entries.isEmpty()) {
            errors.add(new DraftFieldErrorDTO(CLASS, "classes", "Add at least one class."));
            return;
        }
        Set<Long> seenClassIds = new HashSet<>();
        boolean allLevelsValid = true;
        int total = 0;
        for (int i = 0; i < entries.size(); i++) {
            ClassEntryDraftDTO entry = entries.get(i);
            String prefix = "classes[" + i + "].";
            if (entry == null) {
                allLevelsValid = false;
                errors.add(new DraftFieldErrorDTO(CLASS, prefix + "classId", "Unknown class."));
                continue;
            }

            CharacterClass cls = findClass(campaignId, entry.getClassId());
            if (cls == null) {
                errors.add(new DraftFieldErrorDTO(CLASS, prefix + "classId", "Unknown class."));
            } else if (!seenClassIds.add(cls.getId())) {
                errors.add(new DraftFieldErrorDTO(CLASS, prefix + "classId", "This class is already added."));
            }

            Integer level = entry.getLevel();
            boolean levelValid = level != null && level >= 1 && level <= 20;
            if (levelValid) {
                total += level;
            } else {
                allLevelsValid = false;
                errors.add(new DraftFieldErrorDTO(CLASS, prefix + "level", LEVEL_MESSAGE));
            }

            if (cls != null && entry.getSubclassId() != null) {
                validateSubclass(campaignId, cls, entry.getSubclassId(), levelValid ? level : null, prefix, errors);
            }
        }
        if (allLevelsValid && total > 20) {
            errors.add(new DraftFieldErrorDTO(CLASS, "classes", "Total level can't exceed 20."));
        }
    }

    private void validateSubclass(Long campaignId, CharacterClass cls, Long subclassId, Integer level,
                                  String prefix, List<DraftFieldErrorDTO> errors) {
        String field = prefix + "subclassId";
        Optional<Feature> selection = subclassCatalog.selectionFeature(cls);
        if (selection.isEmpty()) {
            errors.add(new DraftFieldErrorDTO(CLASS, field, "This class has no subclass choice."));
            return;
        }
        boolean belongs = subclassCatalog.effectiveSet(cls, campaignId).stream()
                .anyMatch(e -> subclassId.equals(e.subclass().getId()));
        if (!belongs) {
            errors.add(new DraftFieldErrorDTO(CLASS, field, "This subclass doesn't belong to the class."));
            return;
        }
        int choiceLevel = selection.get().getLevel();
        if (level != null && level < choiceLevel) {
            errors.add(new DraftFieldErrorDTO(CLASS, field, "Subclass is chosen at level " + choiceLevel + "."));
        }
    }

    private void validateSpecies(Long campaignId, CharacterDraftDTO draft, List<DraftFieldErrorDTO> errors) {
        if (draft.getSpeciesId() == null) {
            errors.add(new DraftFieldErrorDTO(SPECIES, "speciesId", "Choose a species."));
            return;
        }
        Optional<Species> found = speciesCatalog.findVisible(campaignId, draft.getSpeciesId());
        if (found.isEmpty()) {
            errors.add(new DraftFieldErrorDTO(SPECIES, "speciesId", "Unknown species."));
            return;
        }
        Species species = found.get();
        if (!SpeciesCatalog.isLeaf(species)) {
            errors.add(new DraftFieldErrorDTO(SPECIES, "speciesId", "Choose a subspecies."));
            return;
        }
        Set<SizeEnum> sizes = species.getSizes();
        SizeEnum size = draft.getSize();
        if (sizes.size() > 1) {
            if (size == null) {
                errors.add(new DraftFieldErrorDTO(SPECIES, "size", "Choose a size."));
            } else if (!sizes.contains(size)) {
                errors.add(new DraftFieldErrorDTO(SPECIES, "size", "This species can't be " + size + "."));
            }
        } else if (sizes.size() == 1 && size != null && !sizes.contains(size)) {
            errors.add(new DraftFieldErrorDTO(SPECIES, "size", "This species can't be " + size + "."));
        }
    }

    private void validateAbilities(CharacterDraftDTO draft, Map<Ability, Integer> storedScores,
                                   List<DraftFieldErrorDTO> errors) {
        Map<Ability, Integer> abilities = draft.getAbilities();
        for (Ability ability : Ability.values()) {
            Integer score = abilities == null ? null : abilities.get(ability);
            boolean inRange = score != null && score >= 1 && score <= 20;
            boolean keptImported = score != null && score > 20 && score <= MAX_IMPORTED_SCORE
                    && score.equals(storedScores.get(ability));
            if (!inRange && !keptImported) {
                errors.add(new DraftFieldErrorDTO(ABILITIES, "abilities." + ability.name(), SCORE_MESSAGE));
            }
        }
    }
}
