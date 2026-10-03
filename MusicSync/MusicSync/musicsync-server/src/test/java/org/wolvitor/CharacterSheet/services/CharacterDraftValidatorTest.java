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
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.CharacterFeatPick;
import org.wolvitor.CharacterSheet.entities.CharacterPick;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.entities.FeatureRoot;
import org.wolvitor.Classes.entities.FeatureSelectionValue;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.services.FeatCatalog;
import org.wolvitor.Classes.services.SpeciesCatalog;
import org.wolvitor.Classes.services.SubclassCatalog;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.dtos.CharacterSheet.CharacterDraftDTO;
import org.wolvitor.dtos.CharacterSheet.ClassEntryDraftDTO;
import org.wolvitor.dtos.CharacterSheet.DraftFieldErrorDTO;
import org.wolvitor.dtos.CharacterSheet.FeatDraftDTO;
import org.wolvitor.dtos.CharacterSheet.PickDraftDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CharacterSheetView;
import org.wolvitor.enums.Die;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.SizeEnum;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import({CharacterDraftValidator.class, CharacterPickValidator.class, CharacterFeatValidator.class, FeatCatalog.class,
        SubclassCatalog.class, SpeciesCatalog.class, SpellChoiceRules.class,
        org.wolvitor.Spells.services.ClassSpellLists.class})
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
        User dm = entityManager.persist(new User(null, "DM", "dm@draft-validator.invalid", null, null, true, null));
        User other = entityManager.persist(new User(null, "Out", "out@draft-validator.invalid", null, null, true, null));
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
}
