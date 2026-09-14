package org.wolvitor.Modifications.engine;

import org.junit.jupiter.api.Test;
import org.wolvitor.Modifications.entities.Modification;
import org.wolvitor.enums.ModificationType;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ModificationCalculatorTest {

    @Test
    void withNoModificationsReturnsTheBaseValueUnchanged() {
        assertThat(ModificationCalculator.resolve(10, List.of())).isEqualTo(10);
    }

    @Test
    void sumsAllBonusesOnTopOfTheBaseValue() {
        List<Modification> modifications = List.of(
                modification(ModificationType.BONUS, 2),
                modification(ModificationType.BONUS, 3));

        assertThat(ModificationCalculator.resolve(10, modifications)).isEqualTo(15);
    }

    @Test
    void aNegativeBonusSubtractsFromTheBaseValue() {
        List<Modification> modifications = List.of(modification(ModificationType.BONUS, -4));

        assertThat(ModificationCalculator.resolve(10, modifications)).isEqualTo(6);
    }

    @Test
    void setBaseReplacesTheBaseValueBeforeBonusesAreAdded() {
        List<Modification> modifications = List.of(
                modification(ModificationType.SET_BASE, 20),
                modification(ModificationType.BONUS, 1));

        assertThat(ModificationCalculator.resolve(10, modifications)).isEqualTo(21);
    }

    @Test
    void whenMultipleSetBasesExistOnlyTheHighestIsUsed() {
        List<Modification> modifications = List.of(
                modification(ModificationType.SET_BASE, 12),
                modification(ModificationType.SET_BASE, 20),
                modification(ModificationType.SET_BASE, 15));

        assertThat(ModificationCalculator.resolve(10, modifications)).isEqualTo(20);
    }

    @Test
    void overrideIgnoresTheBaseValueAndEveryBonusOrSetBase() {
        List<Modification> modifications = List.of(
                modification(ModificationType.SET_BASE, 20),
                modification(ModificationType.BONUS, 100),
                modification(ModificationType.OVERRIDE, 7));

        assertThat(ModificationCalculator.resolve(10, modifications)).isEqualTo(7);
    }

    @Test
    void whenMultipleOverridesExistOnlyTheHighestIsUsed() {
        List<Modification> modifications = List.of(
                modification(ModificationType.OVERRIDE, 3),
                modification(ModificationType.OVERRIDE, 9),
                modification(ModificationType.OVERRIDE, 5));

        assertThat(ModificationCalculator.resolve(10, modifications)).isEqualTo(9);
    }

    private Modification modification(ModificationType type, int value) {
        Modification modification = new Modification();
        modification.setType(type);
        modification.setValue(value);
        return modification;
    }
}
