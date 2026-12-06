package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.derived.DerivedSheet;
import org.wolvitor.CharacterSheet.derived.SheetCalculator;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.SpellClass;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.ModificationEffect;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.dtos.CharacterSheet.SpellcastingValuesDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ModificationTargetType;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.ValueSource;

import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;

class SpellcastingCalculatorTest {

    private final SpellcastingCalculator calculator = new SpellcastingCalculator();
    private final SheetCalculator sheetCalculator = new SheetCalculator();

    private static SpellClass spellClassFor(Ability ability) {
        SpellClass spellClass = new SpellClass();
        spellClass.setSpellcastingAbility(ability);
        return spellClass;
    }

    private static CharacterClass globalClass(String name, Ability ability) {
        CharacterClass cls = new CharacterClass();
        cls.setName(name);
        cls.setFeatures(new ArrayList<>());
        cls.setSavingThrowProficiencies(new ArrayList<>());
        cls.setSpellcastingAbility(ability);
        return cls;
    }

    // A class entry attached to the character, so the derived proficiency
    // bonus follows the level (levels 5-8 -> +3).
    private static Class entry(Character character, CharacterClass cls, int level, SpellClass... rows) {
        Class entry = new Class();
        entry.setCharacter(character);
        entry.setName(cls == null ? "Unlinked" : cls.getName());
        entry.setLinkedClass(cls);
        entry.setLevel(level);
        for (SpellClass row : rows) {
            row.setCharacterClass(entry);
            entry.getSpellcasting().add(row);
        }
        character.getClasses().add(entry);
        return entry;
    }

    private SpellcastingValuesDTO calc(Character character, Class entry) {
        DerivedSheet sheet = sheetCalculator.derive(character);
        return calculator.calculate(sheet, entry);
    }

    private static Character scores(int str, int dex, int con, int intel, int wis, int cha) {
        Character c = new Character();
        c.setStrength(str);
        c.setDexterity(dex);
        c.setConstitution(con);
        c.setIntelligence(intel);
        c.setWisdom(wis);
        c.setCharisma(cha);
        return c;
    }

    @Test
    void calculatesDcAndAttackBonusFromTheImportedCastingAbility() {
        Character wizard = scores(10, 10, 10, 18, 10, 10);   // INT +4
        Class entry = entry(wizard, null, 5, spellClassFor(Ability.INT));   // PB +3

        SpellcastingValuesDTO values = calc(wizard, entry);

        assertThat(values.getSaveDC()).isEqualTo(15);       // 8 + 3 + 4
        assertThat(values.getAttackBonus()).isEqualTo(7);   // 3 + 4
        assertThat(values.isCalculated()).isTrue();
    }

    // CharacterMath.abilityModifier floors toward negative infinity, so a
    // score of 7 is -2, not -1.
    @Test
    void handlesANegativeAbilityModifier() {
        Character character = scores(10, 10, 10, 10, 10, 7);   // CHA -2
        Class entry = entry(character, null, 1, spellClassFor(Ability.CHA));   // PB +2

        SpellcastingValuesDTO values = calc(character, entry);

        assertThat(values.getSaveDC()).isEqualTo(8);        // 8 + 2 - 2
        assertThat(values.getAttackBonus()).isEqualTo(0);   // 2 - 2
    }

    @Test
    void aNativeClericWithoutSpellClassRowsGetsItsDcFromTheClass() {
        Character character = scores(10, 10, 10, 10, 16, 10);   // WIS +3
        Class entry = entry(character, globalClass("Cleric", Ability.WIS), 5);   // PB +3

        SpellcastingValuesDTO values = calc(character, entry);

        assertThat(values.getSaveDC()).isEqualTo(14);       // 8 + 3 + 3
        assertThat(values.getAttackBonus()).isEqualTo(6);
        assertThat(values.isCalculated()).isTrue();
    }

    @Test
    void eldritchKnightUsesTheSubclassAbility() {
        Character character = scores(10, 10, 10, 14, 10, 10);   // INT +2
        Class entry = entry(character, globalClass("Fighter", null), 3);   // PB +2
        Subclass knight = new Subclass();
        knight.setName("Eldritch Knight");
        knight.setSpellcastingAbility(Ability.INT);
        entry.setLinkedSubclass(knight);

        SpellcastingValuesDTO values = calc(character, entry);

        assertThat(values.getSaveDC()).isEqualTo(12);       // 8 + 2 + 2
        assertThat(values.getAttackBonus()).isEqualTo(4);
        assertThat(values.isCalculated()).isTrue();
    }

    @Test
    void theImportedRowStillWins() {
        Character character = scores(10, 10, 10, 18, 10, 14);   // INT +4, CHA +2
        Class entry = entry(character, globalClass("Wizard", Ability.INT), 1, spellClassFor(Ability.CHA));   // PB +2

        SpellcastingValuesDTO values = calc(character, entry);

        assertThat(values.getSaveDC()).isEqualTo(12);       // 8 + 2 + 2 (CHA)
    }

    @Test
    void aResolvedScoreFeedsTheDc() {
        Character character = scores(10, 10, 10, 10, 15, 10);   // WIS 15 (+2) + 1 -> 16 (+3)
        Class entry = entry(character, globalClass("Cleric", Ability.WIS), 1);   // PB +2
        ModificationEffect bonus = new ModificationEffect();
        bonus.setType(ModificationType.BONUS);
        bonus.setValueSource(ValueSource.FLAT);
        bonus.setFlatValue(1);
        bonus.setLabel("Wisdom +1");
        bonus.setTargetType(ModificationTargetType.ADJUSTABLE_VALUE);
        bonus.setAdjustableValue(AdjustableValue.WISDOM);
        Passive passive = new Passive(null, null, "Wise", null, new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        bonus.setPassive(passive);
        passive.getModificationEffects().add(bonus);
        Feature feature = new Feature();
        feature.setName("Wise");
        feature.setLevel(1);
        feature.setKind(FeatureKind.GRANTED);
        feature.setPassives(new ArrayList<>());
        passive.setFeature(feature);
        feature.getPassives().add(passive);
        feature.setCharacterClass(entry.getLinkedClass());
        entry.getLinkedClass().getFeatures().add(feature);

        SpellcastingValuesDTO values = calc(character, entry);

        assertThat(values.getSaveDC()).isEqualTo(13);       // 8 + 2 + 3
    }

    @Test
    void fallsBackToTheImportedValuesWhenTheAbilityScoreIsMissing() {
        Character character = new Character();
        SpellClass imported = spellClassFor(Ability.INT);
        imported.setSpellSaveDC(13);
        imported.setSpellAttackBonus(5);
        Class entry = entry(character, null, 5, imported);

        SpellcastingValuesDTO values = calc(character, entry);

        assertThat(values.getSaveDC()).isEqualTo(13);
        assertThat(values.getAttackBonus()).isEqualTo(5);
        assertThat(values.isCalculated()).isFalse();
    }

    @Test
    void noAbilityAnywhereFallsBackToTheImportedValues() {
        Character character = scores(10, 10, 10, 18, 10, 10);
        SpellClass noAbility = new SpellClass();
        noAbility.setSpellSaveDC(12);
        Class entry = entry(character, null, 5, noAbility);

        SpellcastingValuesDTO values = calc(character, entry);

        assertThat(values.getSaveDC()).isEqualTo(12);
        assertThat(values.isCalculated()).isFalse();
    }

    // The view must render nothing rather than a zero, so nulls travel through.
    @Test
    void reportsNullsWhenNeitherCalculationNorImportIsAvailable() {
        Character character = new Character();
        SpellcastingValuesDTO values = calc(character, entry(character, null, 1, new SpellClass()));

        assertThat(values.getSaveDC()).isNull();
        assertThat(values.getAttackBonus()).isNull();
        assertThat(values.isCalculated()).isFalse();
    }

    @Test
    void anEntryWithNoRowsAndNoClassFallsBackToNulls() {
        Character character = new Character();
        SpellcastingValuesDTO values = calc(character, entry(character, null, 1));

        assertThat(values.getSaveDC()).isNull();
        assertThat(values.isCalculated()).isFalse();
    }
}
