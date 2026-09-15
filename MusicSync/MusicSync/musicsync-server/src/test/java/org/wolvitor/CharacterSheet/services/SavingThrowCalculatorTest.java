package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.Modifications.entities.SavingThrowModification;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ModificationType;

import static org.assertj.core.api.Assertions.assertThat;

class SavingThrowCalculatorTest {

    private final SavingThrowCalculator calculator = new SavingThrowCalculator();

    @Test
    void aNonProficientSavingThrowIsJustTheRawModifier() {
        Character character = new Character();
        character.setSavingThrowStrength(2);
        character.setSavingThrowStrengthProficient(false);
        character.setProficiencyBonus(4);

        assertThat(calculator.calculate(character, Ability.STR)).isEqualTo(2);
    }

    @Test
    void aProficientSavingThrowAddsTheProficiencyBonus() {
        Character character = new Character();
        character.setSavingThrowWisdom(4);
        character.setSavingThrowWisdomProficient(true);
        character.setProficiencyBonus(4);

        assertThat(calculator.calculate(character, Ability.WIS)).isEqualTo(8);
    }

    @Test
    void appliesAModificationOnTopOfTheProficiencyAdjustedBase() {
        Character character = new Character();
        character.setSavingThrowWisdom(4);
        character.setSavingThrowWisdomProficient(true);
        character.setProficiencyBonus(4);
        SavingThrowModification cloak = new SavingThrowModification();
        cloak.setAbility(Ability.WIS);
        cloak.setType(ModificationType.BONUS);
        cloak.setValue(1);
        character.getSavingThrowModifications().add(cloak);

        assertThat(calculator.calculate(character, Ability.WIS)).isEqualTo(9);
    }

    @Test
    void ignoresModificationsForADifferentAbility() {
        Character character = new Character();
        character.setSavingThrowStrength(2);
        character.setProficiencyBonus(4);
        SavingThrowModification wisdomOnly = new SavingThrowModification();
        wisdomOnly.setAbility(Ability.WIS);
        wisdomOnly.setType(ModificationType.BONUS);
        wisdomOnly.setValue(10);
        character.getSavingThrowModifications().add(wisdomOnly);

        assertThat(calculator.calculate(character, Ability.STR)).isEqualTo(2);
    }
}
