package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.derived.CharacterChoices;
import org.wolvitor.CharacterSheet.entities.CharacterBackgroundReplacement;
import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.CharacterFeatPick;
import org.wolvitor.CharacterSheet.entities.CharacterPick;
import org.wolvitor.CharacterSheet.entities.CharacterSpell;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.Classes.entities.Background;
import org.wolvitor.Classes.entities.BackgroundEquipment;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.entities.FeatureRoot;
import org.wolvitor.Classes.entities.FeatureSelectionValue;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.ProficiencyEffect;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.dtos.CharacterSheet.BackgroundDraftDTO;
import org.wolvitor.dtos.CharacterSheet.BackgroundReplacementDTO;
import org.wolvitor.enums.ItemCategory;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.services.FeatCatalog;
import org.wolvitor.Classes.services.SpeciesCatalog;
import org.wolvitor.Classes.services.SubclassCatalog;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.dtos.CharacterSheet.CharacterDraftDTO;
import org.wolvitor.dtos.CharacterSheet.ClassEntryDraftDTO;
import org.wolvitor.dtos.CharacterSheet.DraftFieldErrorDTO;
import org.wolvitor.dtos.CharacterSheet.FeatDraftDTO;
import org.wolvitor.dtos.CharacterSheet.PickDraftDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.enums.CharacterSheetView;
import org.wolvitor.enums.Die;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.SizeEnum;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import({CharacterDraftValidator.class, CharacterPickValidator.class, CharacterFeatValidator.class, FeatCatalog.class,
        org.wolvitor.Classes.services.BackgroundCatalog.class, SubclassCatalog.class, SpeciesCatalog.class, SpellChoiceRules.class,
        org.wolvitor.Spells.services.ClassSpellLists.class,
        // B3b: the validator asks ClassSpellRules about a draft entry's spells.
        ClassSpellRules.class, SpellBudgetCalculator.class, SpellSlotCalculator.class, CasterProgressionResolver.class})
class CharacterDraftValidatorTest {

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private CharacterDraftValidator validator;

    private Campaign campaignA;
    private Campaign campaignB;
    private CharacterClass fighter;
    private CharacterClass wizard;
    private Subclass champion;
    private Species dwarf;
    private Species hillDwarf;

    @BeforeEach
    void seed() {
        User dm = entityManager.persist(new User(null, "DM", "dm@draft-validator.invalid", null, null, true, null, null));
        User other = entityManager.persist(new User(null, "Out", "out@draft-validator.invalid", null, null, true, null, null));
        campaignA = entityManager.persist(new Campaign("Draft A", "code-draft-a",
                new ArrayList<>(List.of(dm)), dm, Collections.emptyList(),
                new SettingsEntity(null, "Draft A", false)));
        campaignB = entityManager.persist(new Campaign("Draft B", "code-draft-b",
                new ArrayList<>(List.of(other)), other, Collections.emptyList(),
                new SettingsEntity(null, "Draft B", false)));

        fighter = persistClass(null, "Fighter");
        persistFeature(fighter, "Martial Archetype", 3, FeatureKind.SUBCLASS_SELECTION);
        champion = persistSubclass(fighter, null, "Champion");
        wizard = persistClass(null, "Wizard");
        persistFeature(wizard, "Arcane Tradition", 2, FeatureKind.SUBCLASS_SELECTION);

        dwarf = entityManager.persist(new Species(null, null, null, "Dwarf"));
        hillDwarf = new Species(null, null, dwarf, "Hill Dwarf");
        hillDwarf.getSizes().add(SizeEnum.MEDIUM);
        entityManager.persist(hillDwarf);
        dwarf.getSubspecies().add(hillDwarf);
        entityManager.flush();
    }

    private CharacterClass persistClass(Long campaignId, String name) {
        CharacterClass cls = new CharacterClass(null, campaignId, name, new ArrayList<>());
        cls.setHitDie(Die.D10);
        entityManager.persist(cls);
        return cls;
    }

    private void persistFeature(CharacterClass cls, String name, int level, FeatureKind kind) {
        Feature feature = new Feature();
        feature.setName(name);
        feature.setLevel(level);
        feature.setKind(kind);
        feature.setCharacterClass(cls);
        cls.getFeatures().add(feature);
        entityManager.persist(feature);
    }

    private Subclass persistSubclass(CharacterClass parent, Long campaignId, String name) {
        Subclass subclass = new Subclass(null, parent, campaignId, name);
        entityManager.persist(subclass);
        return subclass;
    }

    private static ClassEntryDraftDTO entry(Long classId, Integer level, Long subclassId) {
        ClassEntryDraftDTO e = new ClassEntryDraftDTO();
        e.setClassId(classId);
        e.setLevel(level);
        e.setSubclassId(subclassId);
        return e;
    }

    private CharacterDraftDTO valid() {
        CharacterDraftDTO draft = new CharacterDraftDTO();
        draft.setName("Thorin");
        draft.setClasses(new ArrayList<>(List.of(entry(fighter.getId(), 3, champion.getId()))));
        draft.setSpeciesId(hillDwarf.getId());
        Map<Ability, Integer> scores = new EnumMap<>(Ability.class);
        int score = 10;
        for (Ability ability : Ability.values()) {
            scores.put(ability, score++);
        }
        draft.setAbilities(scores);
        return draft;
    }

    private List<DraftFieldErrorDTO> validate(CharacterDraftDTO draft) {
        entityManager.flush();
        entityManager.clear();
        return validator.validate(campaignA.getId(), draft);
    }

    private void assertSingle(CharacterDraftDTO draft, String tab, String field, String message) {
        List<DraftFieldErrorDTO> errors = validate(draft);
        assertThat(errors).hasSize(1);
        assertThat(errors.get(0).getTab()).isEqualTo(tab);
        assertThat(errors.get(0).getField()).isEqualTo(field);
        assertThat(errors.get(0).getMessage()).isEqualTo(message);
    }

    @Test
    void validBaseline() {
        assertThat(validate(valid())).isEmpty();
    }

    @Test
    void blankName() {
        CharacterDraftDTO d = valid();
        d.setName("  ");
        assertSingle(d, "GENERAL", "name", "Name is required.");
    }

    @Test
    void noClass() {
        CharacterDraftDTO d = valid();
        d.setClasses(new ArrayList<>());
        assertSingle(d, "CLASS", "classes", "Add at least one class.");
    }

    @Test
    void unknownClass() {
        CharacterDraftDTO d = valid();
        d.getClasses().set(0, entry(999_999L, 3, null));
        assertSingle(d, "CLASS", "classes[0].classId", "Unknown class.");
    }

    @Test
    void otherCampaignClass() {
        CharacterClass foreign = persistClass(campaignB.getId(), "Foreign");
        CharacterDraftDTO d = valid();
        d.getClasses().set(0, entry(foreign.getId(), 3, null));
        assertSingle(d, "CLASS", "classes[0].classId", "Unknown class.");
    }

    @Test
    void repeatedClass() {
        CharacterDraftDTO d = valid();
        d.getClasses().add(entry(fighter.getId(), 2, null));
        assertSingle(d, "CLASS", "classes[1].classId", "This class is already added.");
    }

    @Test
    void levelZero() {
        CharacterDraftDTO d = valid();
        d.getClasses().set(0, entry(fighter.getId(), 0, null));
        assertSingle(d, "CLASS", "classes[0].level", "Level must be between 1 and 20.");
    }

    @Test
    void levelNull() {
        CharacterDraftDTO d = valid();
        d.getClasses().set(0, entry(fighter.getId(), null, null));
        assertSingle(d, "CLASS", "classes[0].level", "Level must be between 1 and 20.");
    }

    @Test
    void totalOver20() {
        CharacterDraftDTO d = valid();
        d.getClasses().set(0, entry(fighter.getId(), 15, null));
        d.getClasses().add(entry(wizard.getId(), 6, null));
        assertSingle(d, "CLASS", "classes", "Total level can't exceed 20.");
    }

    @Test
    void foreignSubclass() {
        CharacterClass other = persistClass(null, "Rogue");
        Subclass thief = persistSubclass(other, null, "Thief");
        CharacterDraftDTO d = valid();
        d.getClasses().get(0).setSubclassId(thief.getId());
        assertSingle(d, "CLASS", "classes[0].subclassId", "This subclass doesn't belong to the class.");
    }

    @Test
    void subclassTooEarly() {
        CharacterDraftDTO d = valid();
        d.getClasses().get(0).setLevel(2);
        assertSingle(d, "CLASS", "classes[0].subclassId", "Subclass is chosen at level 3.");
    }

    @Test
    void noSubclassChoice() {
        CharacterClass commoner = persistClass(null, "Commoner");
        Subclass odd = persistSubclass(commoner, null, "Odd");
        CharacterDraftDTO d = valid();
        d.getClasses().set(0, entry(commoner.getId(), 5, odd.getId()));
        assertSingle(d, "CLASS", "classes[0].subclassId", "This class has no subclass choice.");
    }

    @Test
    void noSpecies() {
        CharacterDraftDTO d = valid();
        d.setSpeciesId(null);
        assertSingle(d, "SPECIES", "speciesId", "Choose a species.");
    }

    @Test
    void parentSpecies() {
        CharacterDraftDTO d = valid();
        d.setSpeciesId(dwarf.getId());
        assertSingle(d, "SPECIES", "speciesId", "Choose a subspecies.");
    }

    @Test
    void foreignSpecies() {
        Species foreign = entityManager.persist(new Species(null, campaignB.getId(), null, "Foreign"));
        CharacterDraftDTO d = valid();
        d.setSpeciesId(foreign.getId());
        assertSingle(d, "SPECIES", "speciesId", "Unknown species.");
    }

    @Test
    void sizeMissing() {
        hillDwarf.getSizes().add(SizeEnum.SMALL);
        CharacterDraftDTO d = valid();
        assertSingle(d, "SPECIES", "size", "Choose a size.");
    }

    @Test
    void sizeNotAllowed() {
        CharacterDraftDTO d = valid();
        d.setSize(SizeEnum.LARGE);
        assertSingle(d, "SPECIES", "size", "This species can't be LARGE.");
    }

    @Test
    void scoreMissing() {
        CharacterDraftDTO d = valid();
        d.getAbilities().remove(Ability.CHA);
        assertSingle(d, "ABILITIES", "abilities.CHA", "Enter a score from 1 to 20.");
    }

    @Test
    void scoreOutOfRange() {
        CharacterDraftDTO d = valid();
        d.getAbilities().put(Ability.STR, 21);
        assertSingle(d, "ABILITIES", "abilities.STR", "Enter a score from 1 to 20.");
    }

    private List<DraftFieldErrorDTO> validateUpdate(CharacterDraftDTO draft, Map<Ability, Integer> stored) {
        entityManager.flush();
        entityManager.clear();
        return validator.validate(campaignA.getId(), draft, stored);
    }

    @Test
    void createRejectsAnImportedScoreAbove20() {
        CharacterDraftDTO d = valid();
        d.getAbilities().put(Ability.STR, 24);
        assertSingle(d, "ABILITIES", "abilities.STR", "Enter a score from 1 to 20.");
    }

    @Test
    void updateAcceptsAnUnchangedStoredScoreAbove20() {
        CharacterDraftDTO d = valid();
        d.getAbilities().put(Ability.STR, 24);
        assertThat(validateUpdate(d, Map.of(Ability.STR, 24))).isEmpty();
    }

    @Test
    void updateRejectsAChangedScoreAbove20() {
        CharacterDraftDTO d = valid();
        d.getAbilities().put(Ability.STR, 25);
        List<DraftFieldErrorDTO> errors = validateUpdate(d, Map.of(Ability.STR, 24));
        assertThat(errors).singleElement().satisfies(e -> {
            assertThat(e.getField()).isEqualTo("abilities.STR");
            assertThat(e.getMessage()).isEqualTo("Enter a score from 1 to 20.");
        });
    }

    @Test
    void updateRejectsAStoredScoreAbove30() {
        CharacterDraftDTO d = valid();
        d.getAbilities().put(Ability.STR, 31);
        assertThat(validateUpdate(d, Map.of(Ability.STR, 31))).singleElement()
                .satisfies(e -> assertThat(e.getField()).isEqualTo("abilities.STR"));
    }

    @Test
    void storedScoreOnlyCoversItsOwnAbility() {
        CharacterDraftDTO d = valid();
        d.getAbilities().put(Ability.DEX, 24);
        assertThat(validateUpdate(d, Map.of(Ability.STR, 24))).singleElement()
                .satisfies(e -> assertThat(e.getField()).isEqualTo("abilities.DEX"));
    }

    @Test
    void allProblemsAtOnce() {
        CharacterDraftDTO d = valid();
        d.setName("");
        d.setSpeciesId(null);
        List<DraftFieldErrorDTO> errors = validate(d);
        assertThat(errors).extracting(DraftFieldErrorDTO::getTab).containsExactly("GENERAL", "SPECIES");
    }

    @Test
    void nullClassEntryIsUnknownClass() {
        CharacterDraftDTO d = valid();
        d.getClasses().add(null);
        assertSingle(d, "CLASS", "classes[1].classId", "Unknown class.");
    }

    @Test
    void generalTextFieldsOver255AreRejected() {
        String tooLong = "x".repeat(256);
        Map<String, java.util.function.Consumer<CharacterDraftDTO>> setters = new java.util.LinkedHashMap<>();
        setters.put("name", d -> d.setName(tooLong));
        setters.put("age", d -> d.setAge(tooLong));
        setters.put("faith", d -> d.setFaith(tooLong));
        setters.put("hair", d -> d.setHair(tooLong));
        setters.put("skin", d -> d.setSkin(tooLong));
        setters.put("eyes", d -> d.setEyes(tooLong));
        setters.put("height", d -> d.setHeight(tooLong));
        setters.put("weight", d -> d.setWeight(tooLong));
        setters.put("gender", d -> d.setGender(tooLong));
        setters.forEach((field, setter) -> {
            CharacterDraftDTO d = valid();
            setter.accept(d);
            assertSingle(d, "GENERAL", field, "Max 255 characters.");
        });
    }

    @Test
    void generalTextFieldOf255IsAccepted() {
        CharacterDraftDTO d = valid();
        d.setName("x".repeat(255));
        d.setAge("x".repeat(255));
        assertThat(validate(d)).isEmpty();
    }

    @Test
    void nameIsMeasuredAfterTrimming() {
        CharacterDraftDTO d = valid();
        d.setName("  " + "x".repeat(255) + "  ");
        assertThat(validate(d)).isEmpty();
    }

    @Test
    void blankNameIsReportedInsteadOfLength() {
        CharacterDraftDTO d = valid();
        d.setName(" ".repeat(300));
        assertSingle(d, "GENERAL", "name", "Name is required.");
    }

    @Test
    void invalidResponseCountsProblems() {
        ResponseEntity<?> response = CharacterDraftValidator.invalid(
                List.of(new DraftFieldErrorDTO("GENERAL", "name", "Name is required.")));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isInstanceOf(Map.class);
        assertThat(((Map<?, ?>) response.getBody()).get("message")).isEqualTo("The character has 1 problem(s).");
    }

    // ---- picks (character creation B1) -------------------------------------

    // A CHOICE with one pick from its own level on.
    private Feature persistChoice(FeatureRoot root, String name, int level, SelectionType type) {
        Feature choice = new Feature();
        choice.setName(name);
        choice.setLevel(level);
        choice.setKind(FeatureKind.CHOICE);
        choice.setSelectionType(type);
        choice.getPickCounts().add(new FeaturePickCount(null, choice, level, 1));
        root.adopt(choice);
        root.getFeatures().add(choice);
        entityManager.persist(choice);
        return choice;
    }

    private Feature persistOption(Feature choice, String name) {
        Feature option = new Feature();
        option.setName(name);
        option.setLevel(choice.getLevel());
        option.setKind(FeatureKind.OPTION);
        option.setParentFeature(choice);
        choice.getOptions().add(option);
        entityManager.persist(option);
        return option;
    }

    private static PickDraftDTO pick(Long featureId, List<Long> optionIds, List<String> values, List<Long> skillIds) {
        PickDraftDTO pick = new PickDraftDTO();
        pick.setFeatureId(featureId);
        pick.setOptionIds(optionIds);
        pick.setValues(values);
        pick.setSkillIds(skillIds);
        return pick;
    }

    private static PickDraftDTO unknownChoicePick() {
        return pick(999_999L, List.of(1L), List.of(), List.of());
    }

    @Test
    void pickErrorsComeLast() {
        CharacterDraftDTO d = valid();
        d.setName(" ");
        d.setPicks(List.of(unknownChoicePick()));
        List<DraftFieldErrorDTO> errors = validate(d);
        assertThat(errors).extracting(DraftFieldErrorDTO::getTab).containsExactly("GENERAL", "CLASS");
        assertThat(errors.get(1).getField()).isEqualTo("picks[999999]");
        assertThat(errors.get(1).getMessage()).isEqualTo("This choice isn't available.");
    }

    // P7
    @Test
    void picksAreSkippedWhileClassesAreInvalid() {
        CharacterDraftDTO d = valid();
        d.getClasses().set(0, entry(999_999L, 3, null));
        d.setPicks(List.of(unknownChoicePick()));
        assertSingle(d, "CLASS", "classes[0].classId", "Unknown class.");
    }

    // P7
    @Test
    void picksAreSkippedWhileTheSpeciesIsInvalid() {
        CharacterDraftDTO d = valid();
        d.setSpeciesId(null);
        d.setPicks(List.of(unknownChoicePick()));
        assertSingle(d, "SPECIES", "speciesId", "Choose a species.");
    }

    // P6
    @Test
    void nullPicksAreNotValidated() {
        CharacterDraftDTO d = valid();
        d.setPicks(null);
        assertThat(validate(d)).isEmpty();
    }

    @Test
    void picksOfTheClassItsSubclassAndTheSpeciesAreOpen() {
        Feature style = persistChoice(fighter, "Fighting Style", 1, SelectionType.OPTIONS);
        Feature defense = persistOption(style, "Defense");
        Feature stance = persistChoice(champion, "Stance", 3, SelectionType.OPTIONS);
        Feature bold = persistOption(stance, "Bold");
        Feature tool = persistChoice(hillDwarf, "Tool Proficiency", 1, SelectionType.PROFICIENCY);
        tool.setProficiencyCategory(ProficiencyCategory.TOOL);
        tool.getAllowedValues().add(FeatureSelectionValue.value(tool, "SMITHS_TOOLS"));

        CharacterDraftDTO d = valid();
        d.setPicks(List.of(
                pick(style.getId(), List.of(defense.getId()), List.of(), List.of()),
                pick(stance.getId(), List.of(bold.getId()), List.of(), List.of()),
                pick(tool.getId(), List.of(), List.of("SMITHS_TOOLS"), List.of())));
        assertThat(validate(d)).isEmpty();

        d.setPicks(List.of(pick(tool.getId(), List.of(), List.of("LUTE"), List.of())));
        assertSingle(d, "SPECIES", "picks[" + tool.getId() + "]", "Not an allowed pick.");
    }

    // The subclass counts with its entry's level, like the class.
    @Test
    void aSubclassChoiceAboveTheEntryLevelIsClosed() {
        Feature later = persistChoice(champion, "Additional Fighting Style", 10, SelectionType.OPTIONS);
        Feature option = persistOption(later, "Dueling");
        CharacterDraftDTO d = valid();
        d.setPicks(List.of(pick(later.getId(), List.of(option.getId()), List.of(), List.of())));
        assertSingle(d, "CLASS", "picks[" + later.getId() + "]", "This choice isn't available.");
    }

    // P3: the baseline is empty on create and the stored character's on update.
    @Test
    void proficientBaselineReachesThePickRules() {
        SkillDefinition arcana = new SkillDefinition();
        arcana.setName("Arcana");
        arcana.setMainAbility(Ability.INT);
        arcana.getViews().add(CharacterSheetView.EXPLORATION);
        entityManager.persist(arcana);
        Feature expertise = persistChoice(fighter, "Expertise", 1, SelectionType.PROFICIENCY);
        expertise.setProficiencyCategory(ProficiencyCategory.SKILL);
        expertise.setProficiencyLevel(ProficencyLevel.EXPERTISE);
        expertise.setRequiresProficiency(true);

        CharacterDraftDTO d = valid();
        d.setPicks(List.of(pick(expertise.getId(), List.of(), List.of(), List.of(arcana.getId()))));
        assertSingle(d, "CLASS", "picks[" + expertise.getId() + "]", "You need proficiency in this skill first.");

        entityManager.flush();
        entityManager.clear();
        assertThat(validator.validate(campaignA.getId(), d, Map.of(), Set.of(arcana.getId()))).isEmpty();
    }

    // ---- feats (character creation B2b) ------------------------------------

    private static FeatDraftDTO featEntry(Long rowId, Long featId, Long choiceFeatureId) {
        FeatDraftDTO entry = new FeatDraftDTO();
        entry.setId(rowId);
        entry.setFeatId(featId);
        entry.setChoiceFeatureId(choiceFeatureId);
        return entry;
    }

    @Test
    void featErrorsComeAfterPickErrors() {
        CharacterDraftDTO d = valid();
        d.setPicks(List.of(unknownChoicePick()));
        d.setFeats(List.of(featEntry(null, 999_999L, null)));
        List<DraftFieldErrorDTO> errors = validate(d);
        assertThat(errors).extracting(DraftFieldErrorDTO::getTab).containsExactly("CLASS", "FEATS");
        assertThat(errors).extracting(DraftFieldErrorDTO::getField).containsExactly("picks[999999]", "feats[0]");
        assertThat(errors.get(1).getMessage()).isEqualTo("Unknown feat.");
    }

    @Test
    void featsAreSkippedWhileClassesAreInvalid() {
        CharacterDraftDTO d = valid();
        d.getClasses().set(0, entry(999_999L, 3, null));
        d.setFeats(List.of(featEntry(null, 999_999L, null)));
        assertSingle(d, "CLASS", "classes[0].classId", "Unknown class.");
    }

    @Test
    void nullFeatsAreNotValidated() {
        CharacterDraftDTO d = valid();
        d.setFeats(null);
        assertThat(validate(d)).isEmpty();
    }

    // Feats are checked without picks too, against the draft's own sources.
    @Test
    void aFeatOnTheSpeciesFeatChoiceIsValid() {
        Feature featChoice = persistChoice(hillDwarf, "Feat", 1, SelectionType.FEAT);
        Feat alert = entityManager.persist(new Feat(null, null, "Alert"));
        CharacterDraftDTO d = valid();
        d.setFeats(List.of(featEntry(null, alert.getId(), featChoice.getId())));
        assertThat(validate(d)).isEmpty();

        d.setFeats(List.of(featEntry(null, alert.getId(), null)));
        assertSingle(d, "FEATS", "feats[0]", "Attach this feat to a choice.");
    }

    // Controller ruling (P6): with picks null the stored picks stay, so they
    // decide which FEAT choices are open.
    @Test
    void featsWithoutPicksUseTheStoredPicks() {
        Feature asi = persistChoice(fighter, "Ability Score Improvement", 3, SelectionType.OPTIONS);
        Feature featOption = persistOption(asi, "Feat");
        Feature featChoice = new Feature();
        featChoice.setName("Feat");
        featChoice.setLevel(3);
        featChoice.setKind(FeatureKind.CHOICE);
        featChoice.setSelectionType(SelectionType.FEAT);
        featChoice.getPickCounts().add(new FeaturePickCount(null, featChoice, 3, 1));
        featChoice.setParentFeature(featOption);
        featOption.getOptions().add(featChoice);
        entityManager.persist(featChoice);
        Feat alert = entityManager.persist(new Feat(null, null, "Alert"));
        Character stored = new Character();
        stored.setCampaignId(campaignA.getId());
        stored.getPicks().add(CharacterPick.option(stored, asi, featOption));
        entityManager.persist(stored);
        entityManager.flush();

        CharacterDraftDTO d = valid();
        d.setPicks(null);
        d.setFeats(List.of(featEntry(null, alert.getId(), featChoice.getId())));
        assertThat(validator.validate(campaignA.getId(), d, Map.of(), Set.of(), stored)).isEmpty();
        // On create there are no stored picks: the choice is closed.
        assertThat(validator.validate(campaignA.getId(), d)).singleElement()
                .satisfies(e -> assertThat(e.getMessage()).isEqualTo("This choice isn't available."));
    }

    // B2b final review: a skill picked through a feat counts as proficiency
    // for an Expertise choice -- the draft's feats, or the stored ones when
    // the draft leaves feats alone.
    @Test
    void expertiseAcceptsASkillPickedThroughAFeat() {
        SkillDefinition stealth = new SkillDefinition();
        stealth.setName("Stealth");
        stealth.setMainAbility(Ability.DEX);
        stealth.getViews().add(CharacterSheetView.EXPLORATION);
        entityManager.persist(stealth);
        Feature expertise = persistChoice(fighter, "Expertise", 1, SelectionType.PROFICIENCY);
        expertise.setProficiencyCategory(ProficiencyCategory.SKILL);
        expertise.setProficiencyLevel(ProficencyLevel.EXPERTISE);
        expertise.setRequiresProficiency(true);
        Feature featChoice = persistChoice(hillDwarf, "Feat", 1, SelectionType.FEAT);
        Feat skilled = entityManager.persist(new Feat(null, null, "Skilled"));
        Feature skilledPicks = persistChoice(skilled, "Proficiencies", 1, SelectionType.PROFICIENCY);
        skilledPicks.setProficiencyCategory(ProficiencyCategory.SKILL);
        skilledPicks.setSecondProficiencyCategory(ProficiencyCategory.TOOL);

        CharacterDraftDTO d = valid();
        d.setPicks(List.of(pick(expertise.getId(), List.of(), List.of(), List.of(stealth.getId()))));
        FeatDraftDTO skilledEntry = featEntry(null, skilled.getId(), featChoice.getId());
        skilledEntry.setPicks(List.of(pick(skilledPicks.getId(), List.of(), List.of(), List.of(stealth.getId()))));
        d.setFeats(List.of(skilledEntry));
        assertThat(validate(d)).isEmpty();

        skilledEntry.setPicks(List.of());
        assertSingle(d, "CLASS", "picks[" + expertise.getId() + "]", "You need proficiency in this skill first.");

        Character stored = new Character();
        stored.setCampaignId(campaignA.getId());
        entityManager.persist(stored);
        // Unattached: active whatever the stored classes and species are.
        CharacterFeat row = new CharacterFeat(null, stored, "Skilled", skilled, 0);
        row.getPicks().add(CharacterFeatPick.skill(row, skilledPicks, stealth));
        stored.getFeats().add(row);
        entityManager.persist(row);
        entityManager.flush();
        d.setFeats(null);
        assertThat(validator.validate(campaignA.getId(), d, Map.of(), Set.of(), stored)).isEmpty();
    }

    // A stored row is known only on update, through the stored character.
    @Test
    void theStoredCharacterReachesTheFeatRules() {
        Feat alert = entityManager.persist(new Feat(null, null, "Alert"));
        Character stored = new Character();
        stored.setCampaignId(campaignA.getId());
        stored.setImported(true);
        entityManager.persist(stored);
        CharacterFeat row = new CharacterFeat(null, stored, "Alert", alert, 0);
        stored.getFeats().add(row);
        entityManager.persist(row);
        entityManager.flush();

        CharacterDraftDTO d = valid();
        d.setFeats(List.of(featEntry(row.getId(), alert.getId(), null)));
        assertThat(validator.validate(campaignA.getId(), d, Map.of(), Set.of(), stored)).isEmpty();
        assertThat(validator.validate(campaignA.getId(), d, Map.of(), Set.of())).singleElement().satisfies(e -> {
            assertThat(e.getTab()).isEqualTo("FEATS");
            assertThat(e.getField()).isEqualTo("feats[0]");
            assertThat(e.getMessage()).isEqualTo("Unknown feat.");
        });
    }

    // ---- character creation B3b Task 5: chosen spells (checks 1-5) ----

    private CharacterClass sorcerer;
    private CharacterClass cleric;
    private Spell bolt;        // cantrip, sorcerer
    private Spell shield;      // level 1, sorcerer
    private Spell web;         // level 2, sorcerer
    private Spell fireball;    // level 3, sorcerer
    private Spell bless;       // level 1, cleric

    // A level 3 sorcerer casts up to level 2 and has cantrips; so does a
    // level 3 cleric. The fighter casts nothing.
    private void persistCasters() {
        sorcerer = persistCaster("Sorcerer", CasterProgression.FULL, Ability.CHA);
        entityManager.persist(new ClassSpellBudget(null, sorcerer, 3, 4, 4));
        cleric = persistCaster("Cleric", CasterProgression.FULL, Ability.WIS);
        entityManager.persist(new ClassSpellBudget(null, cleric, 3, 3, null));
        bolt = persistSpell(null, "Fire Bolt", 0, sorcerer);
        shield = persistSpell(null, "Shield", 1, sorcerer);
        web = persistSpell(null, "Web", 2, sorcerer);
        fireball = persistSpell(null, "Fireball", 3, sorcerer);
        bless = persistSpell(null, "Bless", 1, cleric);
        entityManager.flush();
    }

    private CharacterClass persistCaster(String name, CasterProgression progression, Ability ability) {
        CharacterClass cls = persistClass(null, name);
        cls.setSourceKey(name.toLowerCase());
        cls.setCasterProgression(progression);
        cls.setSpellcastingAbility(ability);
        return cls;
    }

    // On the standard list of the given classes.
    private Spell persistSpell(Long campaignId, String name, int level, CharacterClass... lists) {
        Spell spell = new Spell();
        spell.setCampaignId(campaignId);
        spell.setName(name);
        spell.setLevel(level);
        spell.getCastingClasses().addAll(List.of(lists));
        return entityManager.persist(spell);
    }

    private static ClassEntryDraftDTO entry(CharacterClass cls, int level, Spell... spells) {
        ClassEntryDraftDTO e = entry(cls.getId(), level, null);
        e.setSpellIds(spells == null ? null : new ArrayList<>(java.util.Arrays.stream(spells).map(Spell::getId).toList()));
        return e;
    }

    // The valid fighter 3 (no spell list sent) plus the given entries.
    private CharacterDraftDTO spellDraft(ClassEntryDraftDTO... more) {
        CharacterDraftDTO draft = valid();
        draft.getClasses().addAll(List.of(more));
        return draft;
    }

    // A stored character with one level 3 entry per class.
    private Character storedWith(CharacterClass... classes) {
        Character stored = new Character();
        stored.setCampaignId(campaignA.getId());
        for (CharacterClass cls : classes) {
            Class e = new Class();
            e.setCharacter(stored);
            e.setName(cls.getName());
            e.setLinkedClass(cls);
            e.setLevel(3);
            stored.getClasses().add(e);
        }
        return entityManager.persist(stored);
    }

    private static Class entryOf(Character stored, CharacterClass cls) {
        return stored.getClasses().stream()
                .filter(e -> e.getLinkedClass() != null && e.getLinkedClass().getId().equals(cls.getId()))
                .findFirst().orElseThrow();
    }

    private void storeSpell(Character stored, Class through, Spell spell, boolean prepared) {
        CharacterSpell row = new CharacterSpell(null, stored, spell, prepared, true);
        row.setCharacterClass(through);
        entityManager.persist(row);
    }

    private List<DraftFieldErrorDTO> validateStored(CharacterDraftDTO draft, Character stored) {
        entityManager.flush();
        entityManager.clear();
        return validator.validate(campaignA.getId(), draft, Map.of(), Set.of(),
                entityManager.find(Character.class, stored.getId()));
    }

    private static org.assertj.core.groups.Tuple error(String field, String message) {
        return org.assertj.core.groups.Tuple.tuple("SPELLS", field, message);
    }

    private static List<org.assertj.core.groups.Tuple> tuples(List<DraftFieldErrorDTO> errors) {
        return errors.stream()
                .map(e -> org.assertj.core.groups.Tuple.tuple(e.getTab(), e.getField(), e.getMessage())).toList();
    }

    @Test
    void chosenSpellsThatFitAreValid() {
        persistCasters();
        assertThat(validate(spellDraft(entry(sorcerer, 3, bolt, shield, web), entry(cleric, 3, bless)))).isEmpty();
    }

    @Test
    void spellErrorsCarryTabAndField() {
        persistCasters();
        assertSingle(spellDraft(entry(sorcerer, 3, bolt, fireball)),
                "SPELLS", "classes[1].spells[" + fireball.getId() + "]", "Sorcerer can't cast level 3 spells yet.");
    }

    // The entry's own class level decides, not the character's.
    @Test
    void theEntrysLevelDecidesTheCastableLevel() {
        persistCasters();
        entityManager.persist(new ClassSpellBudget(null, sorcerer, 5, 5, 6));
        assertThat(validate(spellDraft(entry(sorcerer, 5, fireball)))).isEmpty();
        assertSingle(spellDraft(entry(sorcerer, 1, web)),
                "SPELLS", "classes[1].spells[" + web.getId() + "]", "Sorcerer can't cast level 2 spells yet.");
    }

    @Test
    void aSpellOffTheClassListIsRejected() {
        persistCasters();
        assertSingle(spellDraft(entry(sorcerer, 3, bless)),
                "SPELLS", "classes[1].spells[" + bless.getId() + "]", "Not on the Sorcerer spell list.");
    }

    @Test
    void theSameNewSpellThroughTwoClassesIsRejectedOnBoth() {
        persistCasters();
        Spell light = persistSpell(null, "Light", 0, sorcerer, cleric);
        assertThat(tuples(validate(spellDraft(entry(sorcerer, 3, light), entry(cleric, 3, light)))))
                .containsExactly(
                        error("classes[1].spells[" + light.getId() + "]", "Already chosen through Cleric."),
                        error("classes[2].spells[" + light.getId() + "]", "Already chosen through Sorcerer."));
    }

    // On create nothing is stored, so nothing is exempt; on update the
    // entry's stored chosen spells are (block new, keep existing).
    @Test
    void createHasNoStoredSpells() {
        persistCasters();
        Character stored = storedWith(fighter, sorcerer);
        storeSpell(stored, entryOf(stored, sorcerer), fireball, true);
        storeSpell(stored, entryOf(stored, sorcerer), bless, true);
        CharacterDraftDTO draft = spellDraft(entry(sorcerer, 3, fireball, bless, bolt));

        assertThat(validateStored(draft, stored)).isEmpty();
        assertThat(tuples(validate(draft))).containsExactly(
                error("classes[1].spells[" + fireball.getId() + "]", "Sorcerer can't cast level 3 spells yet."),
                error("classes[1].spells[" + bless.getId() + "]", "Not on the Sorcerer spell list."));
    }

    // A switched-off row and another class's row are not this entry's chosen spells.
    @Test
    void onlyTheEntrysOwnSwitchedOnRowsAreExempt() {
        persistCasters();
        Character stored = storedWith(fighter, sorcerer, cleric);
        storeSpell(stored, entryOf(stored, sorcerer), fireball, false);
        storeSpell(stored, entryOf(stored, cleric), bless, true);

        assertThat(tuples(validateStored(spellDraft(entry(sorcerer, 3, fireball, bless),
                entry(cleric, 3, bless)), stored))).containsExactly(
                error("classes[1].spells[" + fireball.getId() + "]", "Sorcerer can't cast level 3 spells yet."),
                error("classes[1].spells[" + bless.getId() + "]", "Already chosen through Cleric."));
    }

    // P7: the baseline follows the class, so a stored spell is kept when the
    // entry's level or position changes.
    @Test
    void storedSpellsStayWhenTheLevelIsLowered() {
        persistCasters();
        Character stored = storedWith(sorcerer, fighter);
        storeSpell(stored, entryOf(stored, sorcerer), web, true);

        assertThat(validateStored(spellDraft(entry(sorcerer, 1, web)), stored)).isEmpty();
    }

    @Test
    void chosenElsewhereOutsideTheDraft() {
        persistCasters();
        Character stored = storedWith(fighter, sorcerer, cleric);
        Class unlinked = new Class();
        unlinked.setCharacter(stored);
        unlinked.setName("Mystic");
        unlinked.setLevel(2);
        stored.getClasses().add(unlinked);
        entityManager.persist(stored);
        // Shield through the cleric, Web without a class, Fire Bolt on an
        // unlinked entry; a switched-off class-less row does not count.
        storeSpell(stored, entryOf(stored, cleric), shield, true);
        storeSpell(stored, null, web, true);
        storeSpell(stored, unlinked, bolt, true);
        Spell ray = persistSpell(null, "Ray of Frost", 0, sorcerer);
        storeSpell(stored, null, ray, false);

        // The cleric sends no list: its spells stay, so Shield is taken.
        CharacterDraftDTO keepsCleric = spellDraft(entry(sorcerer, 3, shield, web, bolt, ray),
                entry(cleric, 3, (Spell[]) null));
        assertThat(tuples(validateStored(keepsCleric, stored))).containsExactly(
                error("classes[1].spells[" + shield.getId() + "]", "Already chosen through Cleric."),
                error("classes[1].spells[" + web.getId() + "]", "Already chosen without a class."),
                error("classes[1].spells[" + bolt.getId() + "]", "Already chosen through Mystic."));

        // The cleric's list no longer names Shield: it is free.
        CharacterDraftDTO clericLetsGo = spellDraft(entry(sorcerer, 3, shield), entry(cleric, 3));
        assertThat(validateStored(clericLetsGo, stored)).isEmpty();

        // The draft drops the cleric: its rows are deleted on save.
        assertThat(validateStored(spellDraft(entry(sorcerer, 3, shield)), stored)).isEmpty();
    }

    @Test
    void otherCampaignsHomebrewSpellIsUnknown() {
        persistCasters();
        Spell foreign = persistSpell(campaignB.getId(), "Foreign Flame", 1, sorcerer);
        Spell own = persistSpell(campaignA.getId(), "Own Flame", 1, sorcerer);

        assertSingle(spellDraft(entry(sorcerer, 3, own, foreign)),
                "SPELLS", "classes[1].spells[" + foreign.getId() + "]", "Unknown spell.");
    }

    // P3: an entry that does not cast carries no spells -- unless it has
    // stored ones, which stay; a new one is then checked like any other.
    @Test
    void anEntryThatDoesNotCastCarriesNoSpells() {
        persistCasters();
        CharacterDraftDTO draft = valid();
        draft.getClasses().get(0).setSpellIds(new ArrayList<>(List.of(bolt.getId())));
        assertSingle(draft, "SPELLS", "classes[0].spells", "This class can't choose spells.");

        draft.getClasses().get(0).setSpellIds(new ArrayList<>());
        assertThat(validate(draft)).isEmpty();

        Character stored = storedWith(fighter);
        storeSpell(stored, entryOf(stored, fighter), bolt, true);
        draft.getClasses().get(0).setSpellIds(new ArrayList<>(List.of(bolt.getId())));
        assertThat(validateStored(draft, stored)).isEmpty();
        draft.getClasses().get(0).setSpellIds(new ArrayList<>(List.of(bolt.getId(), shield.getId())));
        assertThat(tuples(validateStored(draft, stored))).containsExactly(
                error("classes[0].spells[" + shield.getId() + "]", "Not on the Fighter spell list."));
    }

    // P1: Eldritch Knight chooses from the list its subclass names, at the
    // spell level of its own (third caster) table.
    @Test
    void aSubclassCasterUsesItsOwnListAndTable() {
        persistCasters();
        Subclass knight = persistSubclass(fighter, null, "Eldritch Knight");
        knight.setCasterProgression(CasterProgression.THIRD);
        knight.setSpellcastingAbility(Ability.INT);
        knight.setSpellListClass(sorcerer);
        ClassSpellBudget row = new ClassSpellBudget(null, fighter, 3, 2, 3);
        row.setSubclass(knight);
        entityManager.persist(row);
        CharacterDraftDTO draft = valid();
        draft.getClasses().get(0).setSubclassId(knight.getId());

        draft.getClasses().get(0).setSpellIds(new ArrayList<>(List.of(bolt.getId(), shield.getId())));
        assertThat(validate(draft)).isEmpty();

        draft.getClasses().get(0).setSpellIds(new ArrayList<>(List.of(web.getId(), bless.getId())));
        assertThat(tuples(validate(draft))).containsExactly(
                error("classes[0].spells[" + web.getId() + "]", "Fighter can't cast level 2 spells yet."),
                // R1: the list is the sorcerer's, so the message names it.
                error("classes[0].spells[" + bless.getId() + "]", "Not on the Sorcerer spell list."));
    }

    // R2: a casting class without budget rows has an UNKNOWN cantrip number,
    // which does not block a new cantrip; only a known 0 does.
    @Test
    void anUnknownCantripNumberDoesNotBlockACantrip() {
        persistCasters();
        CharacterClass runeblade = persistCaster("Runeblade", CasterProgression.FULL, Ability.CHA);
        Spell spark = persistSpell(null, "Spark", 0, runeblade);
        Spell ward = persistSpell(null, "Ward", 1, runeblade);
        CharacterClass paladin = persistCaster("Paladin", CasterProgression.HALF, Ability.CHA);
        entityManager.persist(new ClassSpellBudget(null, paladin, 3, 0, null));
        Spell glow = persistSpell(null, "Glow", 0, paladin);

        assertThat(validate(spellDraft(entry(runeblade, 3, spark, ward)))).isEmpty();
        assertSingle(spellDraft(entry(paladin, 3, glow)),
                "SPELLS", "classes[1].spells[" + glow.getId() + "]", "Paladin has no cantrips.");
    }

    @Test
    void aNullSpellIdIsUnknown() {
        persistCasters();
        ClassEntryDraftDTO withNull = entry(sorcerer, 3, bolt);
        withNull.getSpellIds().add(null);

        assertSingle(spellDraft(withNull), "SPELLS", "classes[1].spells[null]", "Unknown spell.");
    }

    @Test
    void spellsAreSkippedWhileClassesAreInvalid() {
        persistCasters();
        CharacterDraftDTO draft = spellDraft(entry(sorcerer, 0, fireball));
        assertSingle(draft, "CLASS", "classes[1].level", "Level must be between 1 and 20.");
    }

    // Spell errors come last, and do not wait for the species.
    @Test
    void spellErrorsComeLast() {
        persistCasters();
        CharacterDraftDTO draft = spellDraft(entry(sorcerer, 3, fireball));
        draft.setName(" ");
        draft.setSpeciesId(null);

        assertThat(validate(draft)).extracting(DraftFieldErrorDTO::getTab)
                .containsExactly("GENERAL", "SPECIES", "SPELLS");
    }

    // ---- background (character creation Part C2) ---------------------------

    private static final String SMITHS = "SMITHS_TOOLS";
    private static final String MASONS = "MASONS_TOOLS";
    private static final String BREWERS = "BREWERS_SUPPLIES";

    private SkillDefinition insight;
    private SkillDefinition religion;
    private SkillDefinition stealthSkill;
    private SkillDefinition arcanaSkill;
    private Background acolyte;

    private SkillDefinition persistStandardSkill(String name) {
        SkillDefinition def = new SkillDefinition();
        def.setName(name);
        def.setMainAbility(Ability.WIS);
        def.getViews().add(CharacterSheetView.EXPLORATION);
        return entityManager.persist(def);
    }

    private Background persistBackground(Long campaignId, String name) {
        Background background = new Background();
        background.setCampaignId(campaignId);
        background.setName(name);
        return entityManager.persist(background);
    }

    private void persistGrant(FeatureRoot root, String name, ProficiencyEffect... effects) {
        Feature feature = new Feature();
        feature.setName(name);
        feature.setLevel(1);
        feature.setKind(FeatureKind.GRANTED);
        Passive passive = new Passive(null, feature, name, null, new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        for (ProficiencyEffect effect : effects) {
            effect.setPassive(passive);
            passive.getProficiencyEffects().add(effect);
        }
        feature.setPassives(new ArrayList<>(List.of(passive)));
        root.adopt(feature);
        root.getFeatures().add(feature);
        entityManager.persist(feature);
    }

    private static ProficiencyEffect skillEffect(SkillDefinition skill) {
        ProficiencyEffect effect = new ProficiencyEffect();
        effect.setCategory(ProficiencyCategory.SKILL);
        effect.setSkillDefinition(skill);
        effect.setLevel(ProficencyLevel.FULL);
        return effect;
    }

    private static ProficiencyEffect toolEffect(String tool) {
        ProficiencyEffect effect = new ProficiencyEffect();
        effect.setCategory(ProficiencyCategory.TOOL);
        effect.setValue(tool);
        return effect;
    }

    // The Acolyte grants Insight, Religion and Smith's Tools. The Fighter
    // grants Insight, Stealth and Smith's Tools: Insight and the tool are duplicates.
    private void persistAcolyte() {
        insight = persistStandardSkill("Insight");
        religion = persistStandardSkill("Religion");
        stealthSkill = persistStandardSkill("Stealth");
        arcanaSkill = persistStandardSkill("Arcana");
        acolyte = persistBackground(null, "Acolyte");
        persistGrant(acolyte, "Acolyte Skills", skillEffect(insight), skillEffect(religion), toolEffect(SMITHS));
        persistGrant(fighter, "Fighter Training", skillEffect(insight), skillEffect(stealthSkill), toolEffect(SMITHS));
    }

    private static BackgroundDraftDTO backgroundDraft(Long id, BackgroundReplacementDTO... replacements) {
        BackgroundDraftDTO dto = new BackgroundDraftDTO();
        dto.setBackgroundId(id);
        dto.setReplacements(new ArrayList<>(Arrays.asList(replacements)));
        return dto;
    }

    private static BackgroundReplacementDTO skillSwap(Long replaced, Long replacement) {
        BackgroundReplacementDTO dto = new BackgroundReplacementDTO();
        dto.setReplacedSkillId(replaced);
        dto.setReplacementSkillId(replacement);
        return dto;
    }

    private static BackgroundReplacementDTO toolSwap(String replaced, String replacement) {
        BackgroundReplacementDTO dto = new BackgroundReplacementDTO();
        dto.setReplacedTool(replaced);
        dto.setReplacementTool(replacement);
        return dto;
    }

    private CharacterDraftDTO withBackground(BackgroundDraftDTO background) {
        CharacterDraftDTO draft = valid();
        draft.setBackground(background);
        return draft;
    }

    private static final String REPLACEMENT_0 = "background.replacements[0]";
    private static final String NOT_A_DUPLICATE = "This proficiency isn't a duplicate.";
    private static final String ALREADY_HELD = "You already have this proficiency.";
    private static final String UNKNOWN_PROFICIENCY = "Unknown proficiency.";

    @Test
    void aBackgroundWithoutReplacementsIsValid() {
        persistAcolyte();
        assertThat(validate(withBackground(backgroundDraft(acolyte.getId())))).isEmpty();
    }

    @Test
    void noBackgroundIsValid() {
        assertThat(validate(withBackground(backgroundDraft(null)))).isEmpty();
    }

    @Test
    void unknownBackgroundId() {
        assertSingle(withBackground(backgroundDraft(999_999L)), "BACKGROUND", "background.backgroundId",
                "Unknown background.");
    }

    @Test
    void anotherCampaignsBackgroundIsUnknown() {
        Background other = persistBackground(campaignB.getId(), "Other");
        assertSingle(withBackground(backgroundDraft(other.getId())), "BACKGROUND", "background.backgroundId",
                "Unknown background.");
    }

    @Test
    void theCampaignsOwnBackgroundIsKnown() {
        Background own = persistBackground(campaignA.getId(), "Own");
        assertThat(validate(withBackground(backgroundDraft(own.getId())))).isEmpty();
    }

    @Test
    void anUnknownBackgroundSkipsThePicks() {
        CharacterDraftDTO draft = withBackground(backgroundDraft(999_999L));
        draft.setPicks(List.of(unknownChoicePick()));
        assertSingle(draft, "BACKGROUND", "background.backgroundId", "Unknown background.");
    }

    @Test
    void replacingADuplicateIsValid() {
        persistAcolyte();
        assertThat(validate(withBackground(backgroundDraft(acolyte.getId(),
                skillSwap(insight.getId(), arcanaSkill.getId()), toolSwap(SMITHS, MASONS))))).isEmpty();
    }

    @Test
    void replacingANonDuplicate() {
        persistAcolyte();
        assertSingle(withBackground(backgroundDraft(acolyte.getId(), skillSwap(religion.getId(), arcanaSkill.getId()))),
                "BACKGROUND", REPLACEMENT_0, NOT_A_DUPLICATE);
    }

    @Test
    void replacingANonDuplicateTool() {
        persistAcolyte();
        assertSingle(withBackground(backgroundDraft(acolyte.getId(), toolSwap(MASONS, BREWERS))),
                "BACKGROUND", REPLACEMENT_0, NOT_A_DUPLICATE);
    }

    // One duplicate gives one replacement, never two free proficiencies.
    @Test
    void replacingTheSameDuplicateTwice() {
        persistAcolyte();
        assertSingle(withBackground(backgroundDraft(acolyte.getId(),
                        skillSwap(insight.getId(), arcanaSkill.getId()),
                        skillSwap(insight.getId(), persistStandardSkill("History").getId()))),
                "BACKGROUND", "background.replacements[1]", NOT_A_DUPLICATE);
    }

    @Test
    void aReplacementHeldFromAnotherSource() {
        persistAcolyte();
        assertSingle(withBackground(backgroundDraft(acolyte.getId(), skillSwap(insight.getId(), stealthSkill.getId()))),
                "BACKGROUND", REPLACEMENT_0, ALREADY_HELD);
    }

    @Test
    void aReplacementTheBackgroundGrants() {
        persistAcolyte();
        assertSingle(withBackground(backgroundDraft(acolyte.getId(), skillSwap(insight.getId(), religion.getId()))),
                "BACKGROUND", REPLACEMENT_0, ALREADY_HELD);
    }

    @Test
    void aReplacementToolHeldFromAnotherSource() {
        persistAcolyte();
        assertSingle(withBackground(backgroundDraft(acolyte.getId(), toolSwap(SMITHS, SMITHS))),
                "BACKGROUND", REPLACEMENT_0, ALREADY_HELD);
    }

    @Test
    void aReplacementTakenByAnotherReplacement() {
        persistAcolyte();
        SkillDefinition history = persistStandardSkill("History");
        persistGrant(acolyte, "More", skillEffect(history));
        persistGrant(fighter, "More", skillEffect(history));
        assertSingle(withBackground(backgroundDraft(acolyte.getId(),
                        skillSwap(insight.getId(), arcanaSkill.getId()),
                        skillSwap(history.getId(), arcanaSkill.getId()))),
                "BACKGROUND", "background.replacements[1]", ALREADY_HELD);
    }

    @Test
    void anUnknownSkillIsAnUnknownProficiency() {
        persistAcolyte();
        assertSingle(withBackground(backgroundDraft(acolyte.getId(), skillSwap(insight.getId(), 999_999L))),
                "BACKGROUND", REPLACEMENT_0, UNKNOWN_PROFICIENCY);
        assertSingle(withBackground(backgroundDraft(acolyte.getId(), skillSwap(999_999L, arcanaSkill.getId()))),
                "BACKGROUND", REPLACEMENT_0, UNKNOWN_PROFICIENCY);
    }

    @Test
    void aSkillWithoutASheetViewCannotBeTheReplacement() {
        persistAcolyte();
        SkillDefinition custom = new SkillDefinition();
        custom.setName("Basket Weaving");
        custom.setMainAbility(Ability.DEX);
        entityManager.persist(custom);
        assertSingle(withBackground(backgroundDraft(acolyte.getId(), skillSwap(insight.getId(), custom.getId()))),
                "BACKGROUND", REPLACEMENT_0, UNKNOWN_PROFICIENCY);
    }

    // A homebrew grant of a skill without a sheet view can still be replaced.
    @Test
    void aDuplicateWithoutASheetViewCanBeReplaced() {
        persistAcolyte();
        SkillDefinition custom = new SkillDefinition();
        custom.setName("Basket Weaving");
        custom.setMainAbility(Ability.DEX);
        entityManager.persist(custom);
        persistGrant(acolyte, "Weaving", skillEffect(custom));
        persistGrant(fighter, "Weaving", skillEffect(custom));
        assertThat(validate(withBackground(backgroundDraft(acolyte.getId(),
                skillSwap(custom.getId(), arcanaSkill.getId()))))).isEmpty();
    }

    @Test
    void anUnknownToolIsAnUnknownProficiency() {
        persistAcolyte();
        assertSingle(withBackground(backgroundDraft(acolyte.getId(), toolSwap(SMITHS, "NOT_A_TOOL"))),
                "BACKGROUND", REPLACEMENT_0, UNKNOWN_PROFICIENCY);
    }

    @Test
    void mixedKindsAreAnUnknownProficiency() {
        persistAcolyte();
        BackgroundReplacementDTO mixed = new BackgroundReplacementDTO();
        mixed.setReplacedSkillId(insight.getId());
        mixed.setReplacementTool(MASONS);
        assertSingle(withBackground(backgroundDraft(acolyte.getId(), mixed)),
                "BACKGROUND", REPLACEMENT_0, UNKNOWN_PROFICIENCY);

        BackgroundReplacementDTO both = skillSwap(insight.getId(), arcanaSkill.getId());
        both.setReplacedTool(SMITHS);
        both.setReplacementTool(MASONS);
        assertSingle(withBackground(backgroundDraft(acolyte.getId(), both)),
                "BACKGROUND", REPLACEMENT_0, UNKNOWN_PROFICIENCY);

        assertSingle(withBackground(backgroundDraft(acolyte.getId(), new BackgroundReplacementDTO())),
                "BACKGROUND", REPLACEMENT_0, UNKNOWN_PROFICIENCY);
        assertSingle(withBackground(backgroundDraft(acolyte.getId(), (BackgroundReplacementDTO) null)),
                "BACKGROUND", REPLACEMENT_0, UNKNOWN_PROFICIENCY);
    }

    @Test
    void replacementsWaitForValidClasses() {
        persistAcolyte();
        CharacterDraftDTO draft = withBackground(backgroundDraft(acolyte.getId(),
                skillSwap(religion.getId(), arcanaSkill.getId())));
        draft.setClasses(new ArrayList<>());
        assertSingle(draft, "CLASS", "classes", "Add at least one class.");
    }

    @Test
    void aFeatsDraftSkillIsADuplicate() {
        persistAcolyte();
        Feat skilled = new Feat();
        skilled.setName("Skilled");
        entityManager.persist(skilled);
        Feature skills = persistChoice(skilled, "Skills", 1, SelectionType.PROFICIENCY);
        skills.setProficiencyCategory(ProficiencyCategory.SKILL);
        Feature featChoice = persistChoice(fighter, "Feat", 1, SelectionType.FEAT);
        FeatDraftDTO entry = featEntry(null, skilled.getId(), featChoice.getId());
        entry.setPicks(List.of(pick(skills.getId(), List.of(), List.of(), List.of(religion.getId()))));
        CharacterDraftDTO draft = withBackground(backgroundDraft(acolyte.getId(),
                skillSwap(religion.getId(), arcanaSkill.getId())));
        draft.setFeats(List.of(entry));

        assertThat(validate(draft)).isEmpty();
    }

    // ---- equipment ---------------------------------------------------------

    private CatalogItem persistItem(String name) {
        CatalogItem item = new CatalogItem();
        item.setName(name);
        item.setCategory(ItemCategory.values()[0]);
        return entityManager.persist(item);
    }

    private void persistRow(Background background, int position, CatalogItem... items) {
        BackgroundEquipment row = new BackgroundEquipment();
        row.setBackground(background);
        row.setPosition(position);
        row.setItems(new ArrayList<>(List.of(items)));
        background.getEquipment().add(row);
        entityManager.persist(row);
    }

    private CatalogItem robes;
    private CatalogItem dice;
    private CatalogItem cards;
    private Background gambler;

    private void persistGambler() {
        robes = persistItem("Robes");
        dice = persistItem("Dice");
        cards = persistItem("Cards");
        gambler = persistBackground(null, "Gambler");
        persistRow(gambler, 0, robes);
        persistRow(gambler, 1, dice, cards);
    }

    private CharacterDraftDTO withEquipment(Long... itemIds) {
        BackgroundDraftDTO background = backgroundDraft(gambler.getId());
        background.setEquipmentItemIds(new ArrayList<>(Arrays.asList(itemIds)));
        return withBackground(background);
    }

    private List<DraftFieldErrorDTO> validateStored(CharacterDraftDTO draft, boolean imported, Background linked) {
        Character stored = new Character();
        stored.setCampaignId(campaignA.getId());
        stored.setImported(imported);
        stored.setLinkedBackground(linked);
        entityManager.persist(stored);
        entityManager.flush();
        entityManager.clear();
        return validator.validate(campaignA.getId(), draft, Map.of(), Set.of(),
                entityManager.find(Character.class, stored.getId()));
    }

    @Test
    void theRowsItemsAreValid() {
        persistGambler();
        assertThat(validate(withEquipment(robes.getId(), cards.getId()))).isEmpty();
    }

    @Test
    void anUnchosenRowIsValid() {
        persistGambler();
        assertThat(validate(withEquipment(robes.getId(), null))).isEmpty();
    }

    @Test
    void anItemOfAnotherRowIsNotAllowed() {
        persistGambler();
        assertSingle(withEquipment(dice.getId(), cards.getId()), "BACKGROUND", "background.equipment[0]",
                "Not an allowed item.");
    }

    @Test
    void aWrongListLengthIsNotAllowed() {
        persistGambler();
        assertSingle(withEquipment(robes.getId()), "BACKGROUND", "background.equipment", "Not an allowed item.");
        assertSingle(withEquipment(robes.getId(), dice.getId(), null), "BACKGROUND", "background.equipment",
                "Not an allowed item.");
    }

    @Test
    void equipmentIsCheckedWhenTheBackgroundChanges() {
        persistGambler();
        Background old = persistBackground(null, "Old");
        assertThat(validateStored(withEquipment(robes.getId()), false, old))
                .extracting(DraftFieldErrorDTO::getField).containsExactly("background.equipment");
    }

    @Test
    void equipmentIsNotCheckedWhileTheBackgroundStays() {
        persistGambler();
        assertThat(validateStored(withEquipment(robes.getId()), false, gambler)).isEmpty();
    }

    // P3 + the owner's ruling: an imported character's Finish grants no items,
    // so it never reads the list.
    @Test
    void equipmentIsNotCheckedForAnImportedCharacter() {
        persistGambler();
        assertThat(validateStored(withEquipment(), true, null)).isEmpty();
    }

    // ---- older clients and picks -------------------------------------------

    private Character persistStored(Background linked, ProficencyLevel skillLevel, SkillDefinition skill,
                                    SkillDefinition replaced, SkillDefinition replacement) {
        Character stored = new Character();
        stored.setCampaignId(campaignA.getId());
        stored.setLinkedBackground(linked);
        if (skill != null) {
            CharacterSkill row = new CharacterSkill();
            row.setCharacter(stored);
            row.setSkillDefinition(skill);
            row.setProficiency(skillLevel);
            stored.getSkills().add(row);
        }
        if (replaced != null) {
            CharacterBackgroundReplacement row = new CharacterBackgroundReplacement();
            row.setCharacter(stored);
            row.setReplacedSkill(replaced);
            row.setReplacementSkill(replacement);
            stored.getBackgroundReplacements().add(row);
        }
        entityManager.persist(stored);
        entityManager.flush();
        entityManager.clear();
        return entityManager.find(Character.class, stored.getId());
    }

    // W1: a stored PDF proficiency is no duplicate source, though the editor
    // passes it as the baseline.
    @Test
    void aStoredPdfProficiencyIsNoDuplicate() {
        persistAcolyte();
        Background scholar = persistBackground(null, "Scholar");
        persistGrant(scholar, "Scholar Skills", skillEffect(religion));
        Character stored = persistStored(null, ProficencyLevel.FULL, religion, null, null);
        CharacterDraftDTO draft = withBackground(backgroundDraft(scholar.getId(),
                skillSwap(religion.getId(), arcanaSkill.getId())));

        List<DraftFieldErrorDTO> errors = validator.validate(campaignA.getId(), draft, Map.of(),
                CharacterChoices.proficientBaseline(stored), stored);

        assertThat(errors).hasSize(1);
        assertThat(errors.get(0).getField()).isEqualTo(REPLACEMENT_0);
        assertThat(errors.get(0).getMessage()).isEqualTo(NOT_A_DUPLICATE);
    }

    // P1: with the background absent nothing of it is read, not even a stale
    // stored replacement that would fail were it sent.
    @Test
    void absentBackgroundSkipsAll() {
        persistAcolyte();
        // Religion is no duplicate of the Fighter: sent in a draft, the row fails.
        assertSingle(withBackground(backgroundDraft(acolyte.getId(), skillSwap(religion.getId(), arcanaSkill.getId()))),
                "BACKGROUND", REPLACEMENT_0, NOT_A_DUPLICATE);
        Character stored = persistStored(acolyte, ProficencyLevel.FULL, insight, religion, arcanaSkill);
        CharacterDraftDTO draft = valid();
        draft.setBackground(null);

        assertThat(validator.validate(campaignA.getId(), draft, Map.of(),
                CharacterChoices.proficientBaseline(stored), stored)).isEmpty();
    }

    private Feature persistBackgroundChoice(Background background) {
        Feature choice = persistChoice(background, "Tongue", 1, SelectionType.PROFICIENCY);
        choice.setProficiencyCategory(ProficiencyCategory.TOOL);
        return choice;
    }

    @Test
    void aPickOfTheBackgroundsChoiceIsValidated() {
        Background sage = persistBackground(null, "Sage");
        Feature choice = persistBackgroundChoice(sage);
        CharacterDraftDTO draft = withBackground(backgroundDraft(sage.getId()));

        draft.setPicks(List.of(pick(choice.getId(), List.of(), List.of(MASONS), List.of())));
        assertThat(validate(draft)).isEmpty();

        draft.setPicks(List.of(pick(choice.getId(), List.of(), List.of(MASONS, SMITHS), List.of())));
        assertSingle(draft, "BACKGROUND", "picks[" + choice.getId() + "]", "Pick at most 1.");
    }

    @Test
    void aPickOfANotChosenBackgroundIsUnavailable() {
        Background sage = persistBackground(null, "Sage");
        Feature choice = persistBackgroundChoice(sage);
        CharacterDraftDTO draft = valid();
        draft.setPicks(List.of(pick(choice.getId(), List.of(), List.of(MASONS), List.of())));
        assertSingle(draft, "CLASS", "picks[" + choice.getId() + "]", "This choice isn't available.");

        draft.setBackground(backgroundDraft(null));
        assertSingle(draft, "CLASS", "picks[" + choice.getId() + "]", "This choice isn't available.");
    }

    @Test
    void aClosedChoiceOfTheDraftsBackgroundKeepsItsTab() {
        Background sage = persistBackground(null, "Sage");
        Feature later = persistChoice(sage, "Later", 9, SelectionType.PROFICIENCY);
        later.setProficiencyCategory(ProficiencyCategory.TOOL);
        CharacterDraftDTO draft = withBackground(backgroundDraft(sage.getId()));
        draft.setPicks(List.of(pick(later.getId(), List.of(), List.of(MASONS), List.of())));
        assertSingle(draft, "BACKGROUND", "picks[" + later.getId() + "]", "This choice isn't available.");
    }

    // P8: an older client sends the linked background's picks back without a background.
    @Test
    void theStoredLinkOpensItsChoicesWhenTheBackgroundIsAbsent() {
        Background sage = persistBackground(null, "Sage");
        Feature choice = persistBackgroundChoice(sage);
        CharacterDraftDTO draft = valid();
        draft.setPicks(List.of(pick(choice.getId(), List.of(), List.of(MASONS), List.of())));

        assertThat(validateStored(draft, false, sage)).isEmpty();
    }

    // The draft's background replaces the stored link for the picks.
    @Test
    void aSwitchClosesTheOldBackgroundsChoices() {
        Background sage = persistBackground(null, "Sage");
        Feature choice = persistBackgroundChoice(sage);
        CharacterDraftDTO draft = withBackground(backgroundDraft(null));
        draft.setPicks(List.of(pick(choice.getId(), List.of(), List.of(MASONS), List.of())));

        assertThat(validateStored(draft, false, sage)).extracting(DraftFieldErrorDTO::getMessage)
                .containsExactly("This choice isn't available.");
    }

    // A proficiency the background gives through a replacement is a proficiency.
    @Test
    void expertiseAcceptsAReplacementSkill() {
        persistAcolyte();
        Feature expertise = persistChoice(fighter, "Expertise", 1, SelectionType.PROFICIENCY);
        expertise.setProficiencyCategory(ProficiencyCategory.SKILL);
        expertise.setProficiencyLevel(ProficencyLevel.EXPERTISE);
        expertise.setRequiresProficiency(true);
        CharacterDraftDTO draft = withBackground(backgroundDraft(acolyte.getId(),
                skillSwap(insight.getId(), arcanaSkill.getId())));
        draft.setPicks(List.of(pick(expertise.getId(), List.of(), List.of(), List.of(arcanaSkill.getId()))));

        assertThat(validate(draft)).isEmpty();
    }
}
