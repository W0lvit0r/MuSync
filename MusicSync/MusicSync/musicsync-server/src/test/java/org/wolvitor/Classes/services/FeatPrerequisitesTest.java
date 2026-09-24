package org.wolvitor.Classes.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.SpellClass;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.FeatPrerequisite;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.ArmorProficiency;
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
}
