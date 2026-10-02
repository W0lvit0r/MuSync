package org.wolvitor.Classes.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.derived.SheetCalculator;
import org.wolvitor.CharacterSheet.derived.SheetFixtures;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.SpellClass;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.FeatPrerequisite;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.ArmorProficiency;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.FeatPrerequisiteType;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// FeatPrerequisites: D9 evaluated against an imported character (D15, A11).
class FeatPrerequisitesTest {

    private final Feat feat = new Feat(1L, null, "Heavy Hitter");

    private FeatPrerequisite prerequisite(FeatPrerequisiteType type) {
        FeatPrerequisite prerequisite = new FeatPrerequisite(null, feat, feat.getPrerequisites().size(), type);
        feat.getPrerequisites().add(prerequisite);
        return prerequisite;
    }

    private static Class entry(Character character, Integer level, boolean caster) {
        Class entry = new Class(null, character, "Fighter", null, level, new ArrayList<>());
        if (caster) {
            SpellClass spellClass = new SpellClass();
            spellClass.setCharacterClass(entry);
            entry.getSpellcasting().add(spellClass);
        }
        character.getClasses().add(entry);
        return entry;
    }

    private static CharacterFeat take(Character character, Feat feat) {
        CharacterFeat row = new CharacterFeat(null, character, feat.getName(), feat, character.getFeats().size());
        character.getFeats().add(row);
        return row;
    }

    @Test
    void levelSumsEveryClassEntryAndIsAtLeast1() { // A11 [mutate]
        FeatPrerequisite level = prerequisite(FeatPrerequisiteType.MIN_LEVEL);
        level.setValue(4);
        Character character = new Character();
        entry(character, 2, false);
        entry(character, null, false);
        CharacterFeat row = take(character, feat);

        assertThat(FeatPrerequisites.totalLevel(new Character())).isEqualTo(1);
        assertThat(FeatPrerequisites.unmet(character, row)).containsExactly("level 4+");
        entry(character, 2, false);
        assertThat(FeatPrerequisites.unmet(character, row)).isEmpty();
    }

    @Test
    void oneOfTheAbilitiesMustReachTheValue() { // D9 [mutate]
        FeatPrerequisite ability = prerequisite(FeatPrerequisiteType.MIN_ABILITY);
        ability.setValue(13);
        ability.getAbilities().addAll(List.of(Ability.DEX, Ability.STR));
        Character weak = new Character();
        weak.setStrength(12);
        weak.setDexterity(10);
        Character nimble = new Character();
        nimble.setStrength(8);
        nimble.setDexterity(13);

        assertThat(FeatPrerequisites.unmet(weak, take(weak, feat))).containsExactly("STR or DEX 13+");
        assertThat(FeatPrerequisites.unmet(nimble, take(nimble, feat))).isEmpty();
    }

    @Test
    void spellcastingComesFromAClassASpeciesOrAnotherFeat() { // A11 [mutate]
        prerequisite(FeatPrerequisiteType.SPELLCASTING);
        Character none = new Character();
        entry(none, 3, false);
        Character classCaster = new Character();
        entry(classCaster, 3, true);
        Character speciesCaster = new Character();
        Species elf = new Species(5L, null, null, "High Elf");
        elf.getSpellcastingAbilities().add(Ability.INT);
        speciesCaster.setLinkedSpecies(elf);
        Character featCaster = new Character();
        Feat initiate = new Feat(2L, null, "Magic Initiate");
        Feature ability = new Feature(20L, null, 1, "d", null, null, new ArrayList<>(), new ArrayList<>());
        ability.setKind(FeatureKind.CHOICE);
        ability.setSelectionType(SelectionType.ABILITY);
        ability.setAbilityPurpose(AbilityPurpose.SPELLCASTING);
        ability.getPickCounts().add(new FeaturePickCount(null, ability, 1, 1));
        ability.setFeat(initiate);
        initiate.getFeatures().add(ability);
        take(featCaster, initiate);

        assertThat(FeatPrerequisites.unmet(none, take(none, feat))).containsExactly("spellcasting");
        assertThat(FeatPrerequisites.unmet(classCaster, take(classCaster, feat))).isEmpty();
        assertThat(FeatPrerequisites.unmet(speciesCaster, take(speciesCaster, feat))).isEmpty();
        assertThat(FeatPrerequisites.unmet(featCaster, take(featCaster, feat))).isEmpty();
    }

    @Test
    void aProficiencyMustBeOnTheCharacter() { // D9 [mutate]
        FeatPrerequisite armor = prerequisite(FeatPrerequisiteType.PROFICIENCY);
        armor.setProficiencyCategory(ProficiencyCategory.ARMOR);
        armor.setProficiencyValue("MEDIUM_ARMOR");
        Character unarmored = new Character();
        Character armored = new Character();
        armored.getArmorProficiencies().add(ArmorProficiency.MEDIUM_ARMOR);

        assertThat(FeatPrerequisites.unmet(unarmored, take(unarmored, feat)))
                .containsExactly("proficiency with Medium Armor");
        assertThat(FeatPrerequisites.unmet(armored, take(armored, feat))).isEmpty();
    }

    @Test
    void aRequiredFeatMustBeAnotherOfTheCharactersFeats() { // D9, A11 [mutate]
        Feat alert = new Feat(3L, null, "Alert");
        FeatPrerequisite requires = prerequisite(FeatPrerequisiteType.FEAT);
        requires.setRequiredFeat(alert);
        Character without = new Character();
        Character with = new Character();
        take(with, alert);

        assertThat(FeatPrerequisites.unmet(without, take(without, feat))).containsExactly("feat 'Alert'");
        assertThat(FeatPrerequisites.unmet(with, take(with, feat))).isEmpty();
    }

    @Test
    void textIsNeverChecked() { // D9
        prerequisite(FeatPrerequisiteType.TEXT).setText("Worships a storm god");
        Character character = new Character();

        assertThat(FeatPrerequisites.unmet(character, take(character, feat))).isEmpty();
    }

    // ---- B2b F6: the derived character, without the feat's own effects ------

    private final SheetCalculator calculator = new SheetCalculator();

    private static FeatPrerequisite requires(CharacterFeat row, FeatPrerequisiteType type) {
        Feat feat = row.getFeat();
        FeatPrerequisite prerequisite = new FeatPrerequisite(null, feat, feat.getPrerequisites().size(), type);
        feat.getPrerequisites().add(prerequisite);
        return prerequisite;
    }

    private static FeatPrerequisite requiresScore(CharacterFeat row, int value, Ability... abilities) {
        FeatPrerequisite prerequisite = requires(row, FeatPrerequisiteType.MIN_ABILITY);
        prerequisite.setValue(value);
        prerequisite.getAbilities().addAll(List.of(abilities));
        return prerequisite;
    }

    private static FeatPrerequisite requiresArmor(CharacterFeat row, ArmorProficiency armor) {
        FeatPrerequisite prerequisite = requires(row, FeatPrerequisiteType.PROFICIENCY);
        prerequisite.setProficiencyCategory(ProficiencyCategory.ARMOR);
        prerequisite.setProficiencyValue(armor.name());
        return prerequisite;
    }

    private List<String> derivedUnmet(Character character, CharacterFeat row) {
        return FeatPrerequisites.unmet(row.getFeat(), FeatPrerequisites.derivedState(character, row, calculator));
    }

    private static Feature plusOne(CharacterFeat row, Ability ability) {
        Feature choice = SheetFixtures.scoreChoice("Ability", 40L + row.getFeatName().length(), 1, 1);
        choice.setFeat(row.getFeat());
        row.getFeat().getFeatures().add(choice);
        SheetFixtures.featAbilityPick(row, choice, ability);
        return choice;
    }

    private static Feature spellcastingChoice(CharacterFeat row) {
        Feature choice = SheetFixtures.pickCount(
                SheetFixtures.choice("Spellcasting ability", 60L, 1, SelectionType.ABILITY), 1, 1);
        choice.setAbilityPurpose(AbilityPurpose.SPELLCASTING);
        choice.setFeat(row.getFeat());
        row.getFeat().getFeatures().add(choice);
        return choice;
    }

    @Test
    void minAbilityUsesTheDerivedScore() {
        Character character = SheetFixtures.character(12, 10, 10, 10, 10, 10);
        SheetFixtures.species(character, "Human", SheetFixtures.feature("Strong", 1, SheetFixtures.passive("Strong",
                SheetFixtures.onValue(AdjustableValue.STRENGTH, SheetFixtures.flat(ModificationType.BONUS, 2)))));
        CharacterFeat row = SheetFixtures.feat(character, "Heavy Hitter");
        requiresScore(row, 13, Ability.STR);

        assertThat(FeatPrerequisites.unmet(character, row)).containsExactly("STR 13+"); // stored 12
        assertThat(derivedUnmet(character, row)).isEmpty(); // 12 + 2
    }

    @Test
    void ownPlusOneDoesNotCount() {
        Character character = SheetFixtures.character(12, 10, 10, 10, 10, 10);
        CharacterFeat row = SheetFixtures.feat(character, "Heavy Hitter");
        plusOne(row, Ability.STR);
        requiresScore(row, 13, Ability.STR);

        assertThat(derivedUnmet(character, row)).containsExactly("STR 13+");
    }

    @Test
    void anotherFeatsPlusOneCounts() {
        Character character = SheetFixtures.character(12, 10, 10, 10, 10, 10);
        CharacterFeat other = SheetFixtures.feat(character, "Other");
        plusOne(other, Ability.STR);
        CharacterFeat row = SheetFixtures.feat(character, "Heavy Hitter");
        requiresScore(row, 13, Ability.STR);

        assertThat(derivedUnmet(character, row)).isEmpty();
    }

    @Test
    void armorProficiencyFromAClassGrantCounts() {
        Character character = SheetFixtures.character(10, 10, 10, 10, 10, 10);
        CharacterClass cls = SheetFixtures.characterClass("Fighter");
        SheetFixtures.classFeature(cls, "Armor Training", 1, SheetFixtures.grants("Armor",
                SheetFixtures.grant(ProficiencyCategory.ARMOR, "MEDIUM_ARMOR", false)));
        SheetFixtures.entry(character, cls, 1, true);
        CharacterFeat row = SheetFixtures.feat(character, "Medium Armor Master");
        requiresArmor(row, ArmorProficiency.MEDIUM_ARMOR);

        assertThat(FeatPrerequisites.unmet(character, row)).containsExactly("proficiency with Medium Armor"); // stored set is empty
        assertThat(derivedUnmet(character, row)).isEmpty();
    }

    @Test
    void ownArmorGrantDoesNotCount() {
        Character character = SheetFixtures.character(10, 10, 10, 10, 10, 10);
        CharacterFeat row = SheetFixtures.feat(character, "Moderately Armored", SheetFixtures.feature("Armor", 1,
                SheetFixtures.grants("Armor", SheetFixtures.grant(ProficiencyCategory.ARMOR, "MEDIUM_ARMOR", false))));
        requiresArmor(row, ArmorProficiency.MEDIUM_ARMOR);

        assertThat(derivedUnmet(character, row)).containsExactly("proficiency with Medium Armor");

        // The same grant from another feat does count.
        SheetFixtures.feat(character, "Armor Training", SheetFixtures.feature("Armor", 1,
                SheetFixtures.grants("Armor", SheetFixtures.grant(ProficiencyCategory.ARMOR, "MEDIUM_ARMOR", false))));
        assertThat(derivedUnmet(character, row)).isEmpty();
    }

    @Test
    void spellcastingFromACasterClass() {
        Character character = SheetFixtures.character();
        CharacterClass cls = SheetFixtures.characterClass("Wizard");
        cls.setCasterProgression(CasterProgression.FULL);
        SheetFixtures.entry(character, cls, 1, true);
        CharacterFeat row = SheetFixtures.feat(character, "War Caster");
        requires(row, FeatPrerequisiteType.SPELLCASTING);

        assertThat(FeatPrerequisites.unmet(character, row)).containsExactly("spellcasting"); // no imported rows
        assertThat(derivedUnmet(character, row)).isEmpty();
    }

    @Test
    void spellcastingFromACasterSubclass() {
        Character character = SheetFixtures.character();
        CharacterClass cls = SheetFixtures.characterClass("Fighter");
        cls.setCasterProgression(CasterProgression.NONE);
        Class entry = SheetFixtures.entry(character, cls, 3, true);
        Subclass knight = new Subclass();
        knight.setCasterProgression(CasterProgression.THIRD);
        CharacterFeat row = SheetFixtures.feat(character, "War Caster");
        requires(row, FeatPrerequisiteType.SPELLCASTING);

        assertThat(derivedUnmet(character, row)).containsExactly("spellcasting");
        entry.setLinkedSubclass(knight);
        assertThat(derivedUnmet(character, row)).isEmpty();
    }

    @Test
    void spellcastingFromTheSpecies() {
        Character character = SheetFixtures.character();
        Species elf = SheetFixtures.species(character, "High Elf");
        CharacterFeat row = SheetFixtures.feat(character, "War Caster");
        requires(row, FeatPrerequisiteType.SPELLCASTING);

        assertThat(derivedUnmet(character, row)).containsExactly("spellcasting");
        elf.getSpellcastingAbilities().add(Ability.INT);
        assertThat(derivedUnmet(character, row)).isEmpty();
    }

    @Test
    void spellcastingFromAnotherFeat() {
        Character character = SheetFixtures.character();
        CharacterFeat initiate = SheetFixtures.feat(character, "Magic Initiate");
        spellcastingChoice(initiate);
        CharacterFeat row = SheetFixtures.feat(character, "War Caster");
        spellcastingChoice(row); // the feat's own choice does not count
        requires(row, FeatPrerequisiteType.SPELLCASTING);

        assertThat(derivedUnmet(character, row)).isEmpty();
        assertThat(derivedUnmet(character, initiate)).isEmpty(); // no prerequisites of its own
        character.getFeats().remove(initiate);
        assertThat(derivedUnmet(character, row)).containsExactly("spellcasting");
    }

    @Test
    void nonCasterIsUnmet() {
        Character character = SheetFixtures.character();
        CharacterClass cls = SheetFixtures.characterClass("Fighter");
        cls.setCasterProgression(CasterProgression.NONE);
        SheetFixtures.entry(character, cls, 5, true);
        CharacterFeat row = SheetFixtures.feat(character, "War Caster");
        requires(row, FeatPrerequisiteType.SPELLCASTING);

        assertThat(derivedUnmet(character, row)).containsExactly("spellcasting");
    }

    @Test
    void minLevelUsesTotalLevel() {
        Character character = SheetFixtures.character();
        SheetFixtures.entry(character, SheetFixtures.characterClass("Fighter"), 2, true);
        SheetFixtures.entry(character, null, 1, false);
        CharacterFeat row = SheetFixtures.feat(character, "Heavy Hitter");
        requires(row, FeatPrerequisiteType.MIN_LEVEL).setValue(4);

        assertThat(derivedUnmet(character, row)).containsExactly("level 4+");
        SheetFixtures.entry(character, null, 1, false);
        assertThat(derivedUnmet(character, row)).isEmpty();
    }

    @Test
    void requiredFeatLooksAtOtherActiveRows() {
        Character character = SheetFixtures.character();
        Feat alert = new Feat(3L, null, "Alert");
        CharacterFeat row = SheetFixtures.feat(character, "Heavy Hitter");
        requires(row, FeatPrerequisiteType.FEAT).setRequiredFeat(alert);

        assertThat(derivedUnmet(character, row)).containsExactly("feat 'Alert'");

        // A row on a choice that is not open is not active.
        CharacterFeat inactive = SheetFixtures.feat(character, "Alert");
        inactive.getFeat().setId(3L);
        inactive.setChoiceFeature(SheetFixtures.choice("Feat", 70L, 1, SelectionType.FEAT));
        assertThat(derivedUnmet(character, row)).containsExactly("feat 'Alert'");

        inactive.setChoiceFeature(null);
        assertThat(derivedUnmet(character, row)).isEmpty();

        // The feat itself never satisfies its own requirement.
        row.getFeat().setId(3L);
        character.getFeats().remove(inactive);
        assertThat(derivedUnmet(character, row)).containsExactly("feat 'Alert'");
    }

    @Test
    void textIsNeverCheckedOnTheDerivedCharacter() {
        Character character = SheetFixtures.character();
        CharacterFeat row = SheetFixtures.feat(character, "Chosen");
        requires(row, FeatPrerequisiteType.TEXT).setText("Worships a storm god");

        assertThat(derivedUnmet(character, row)).isEmpty();
    }

    @Test
    void unmetTextsKeepTheExistingWording() {
        Character character = SheetFixtures.character(8, 8, 10, 10, 10, 10);
        CharacterFeat row = SheetFixtures.feat(character, "Everything");
        requiresScore(row, 13, Ability.STR, Ability.DEX);
        requires(row, FeatPrerequisiteType.SPELLCASTING);
        requiresArmor(row, ArmorProficiency.MEDIUM_ARMOR);
        requires(row, FeatPrerequisiteType.MIN_LEVEL).setValue(4);
        requires(row, FeatPrerequisiteType.FEAT).setRequiredFeat(new Feat(3L, null, "Alert"));

        assertThat(derivedUnmet(character, row)).containsExactly("STR or DEX 13+", "spellcasting",
                "proficiency with Medium Armor", "level 4+", "feat 'Alert'");
    }
}
