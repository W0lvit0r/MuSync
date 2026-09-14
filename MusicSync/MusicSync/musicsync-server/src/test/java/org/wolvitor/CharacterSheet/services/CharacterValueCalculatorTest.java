package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.Modifications.entities.CharacterValueModification;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.ModificationType;

import static org.assertj.core.api.Assertions.assertThat;

class CharacterValueCalculatorTest {

    private final CharacterValueCalculator calculator = new CharacterValueCalculator();

    @Test
    void withNoModificationsReturnsTheScalarFieldAsIs() {
        Character character = new Character();
        character.setArmorClass(16);

        assertThat(calculator.calculate(character, AdjustableValue.ARMOR_CLASS)).isEqualTo(16);
    }

    @Test
    void appliesABonusModificationOnTopOfTheAbilityScore() {
        Character character = new Character();
        character.setStrength(14);
        character.getValueModifications().add(bonus(AdjustableValue.STRENGTH, 2));

        assertThat(calculator.calculate(character, AdjustableValue.STRENGTH)).isEqualTo(16);
    }

    @Test
    void ignoresModificationsForADifferentSlot() {
        Character character = new Character();
        character.setInitiative(1);
        character.getValueModifications().add(bonus(AdjustableValue.ARMOR_CLASS, 5));

        assertThat(calculator.calculate(character, AdjustableValue.INITIATIVE)).isEqualTo(1);
    }

    @Test
    void aNullScalarFieldIsTreatedAsZero() {
        Character character = new Character();

        assertThat(calculator.calculate(character, AdjustableValue.CHARISMA)).isZero();
    }

    private CharacterValueModification bonus(AdjustableValue slot, int value) {
        CharacterValueModification modification = new CharacterValueModification();
        modification.setSlot(slot);
        modification.setType(ModificationType.BONUS);
        modification.setValue(value);
        return modification;
    }
}
