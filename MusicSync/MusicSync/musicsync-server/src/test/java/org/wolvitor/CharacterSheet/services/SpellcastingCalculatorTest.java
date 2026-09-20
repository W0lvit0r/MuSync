package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.SpellClass;
import org.wolvitor.dtos.CharacterSheet.SpellcastingValuesDTO;
import org.wolvitor.enums.Ability;

import static org.assertj.core.api.Assertions.assertThat;

class SpellcastingCalculatorTest {

    private final SpellcastingCalculator calculator = new SpellcastingCalculator();

    private static SpellClass spellClassFor(Ability ability) {
        SpellClass spellClass = new SpellClass();
        spellClass.setSpellcastingAbility(ability);
        return spellClass;
    }

    @Test
    void calculatesDcAndAttackBonusFromTheCastingAbility() {
        Character wizard = new Character();
        wizard.setIntelligence(18);      // modifier +4
        wizard.setProficiencyBonus(3);

        SpellcastingValuesDTO values = calculator.calculate(wizard, spellClassFor(Ability.INT));

        assertThat(values.getSaveDC()).isEqualTo(15);       // 8 + 3 + 4
        assertThat(values.getAttackBonus()).isEqualTo(7);   // 3 + 4
        assertThat(values.isCalculated()).isTrue();
    }

    // CharacterMath.abilityModifier floors toward negative infinity, so a
    // score of 7 is -2, not -1. This asserts the calculator goes through
    // that shared helper rather than re-deriving the formula.
    @Test
    void handlesANegativeAbilityModifier() {
        Character character = new Character();
        character.setCharisma(7);        // modifier -2
        character.setProficiencyBonus(2);

        SpellcastingValuesDTO values = calculator.calculate(character, spellClassFor(Ability.CHA));

        assertThat(values.getSaveDC()).isEqualTo(8);        // 8 + 2 - 2
        assertThat(values.getAttackBonus()).isEqualTo(0);   // 2 - 2
    }

    @Test
    void fallsBackToTheImportedValuesWhenTheProficiencyBonusIsMissing() {
        Character character = new Character();
        character.setWisdom(16);
        character.setProficiencyBonus(null);
        SpellClass imported = spellClassFor(Ability.WIS);
        imported.setSpellSaveDC(14);
        imported.setSpellAttackBonus(6);

        SpellcastingValuesDTO values = calculator.calculate(character, imported);

        assertThat(values.getSaveDC()).isEqualTo(14);
        assertThat(values.getAttackBonus()).isEqualTo(6);
        assertThat(values.isCalculated()).isFalse();
    }

    @Test
    void fallsBackWhenTheAbilityScoreIsMissing() {
        Character character = new Character();
        character.setProficiencyBonus(3);
        SpellClass imported = spellClassFor(Ability.INT);
        imported.setSpellSaveDC(13);
        imported.setSpellAttackBonus(5);

        SpellcastingValuesDTO values = calculator.calculate(character, imported);

        assertThat(values.getSaveDC()).isEqualTo(13);
        assertThat(values.isCalculated()).isFalse();
    }

    @Test
    void fallsBackWhenTheCastingAbilityIsUnknown() {
        Character character = new Character();
        character.setIntelligence(18);
        character.setProficiencyBonus(3);
        SpellClass noAbility = new SpellClass();
        noAbility.setSpellSaveDC(12);

        SpellcastingValuesDTO values = calculator.calculate(character, noAbility);

        assertThat(values.getSaveDC()).isEqualTo(12);
        assertThat(values.isCalculated()).isFalse();
    }

    // A character imported from a PDF that had neither -- the view must
    // render nothing rather than a zero, so nulls travel through.
    @Test
    void reportsNullsWhenNeitherCalculationNorImportIsAvailable() {
        SpellcastingValuesDTO values = calculator.calculate(new Character(), new SpellClass());

        assertThat(values.getSaveDC()).isNull();
        assertThat(values.getAttackBonus()).isNull();
        assertThat(values.isCalculated()).isFalse();
    }

    @Test
    void aNullSpellClassFallsBackToNulls() {
        SpellcastingValuesDTO values = calculator.calculate(new Character(), null);

        assertThat(values.getSaveDC()).isNull();
        assertThat(values.isCalculated()).isFalse();
    }
}
