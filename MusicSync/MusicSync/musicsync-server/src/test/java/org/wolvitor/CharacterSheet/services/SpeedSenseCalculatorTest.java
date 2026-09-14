package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.entities.SenseEntry;
import org.wolvitor.CharacterSheet.entities.SpeedEntry;
import org.wolvitor.Modifications.entities.SenseModification;
import org.wolvitor.Modifications.entities.SpeedModification;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.SenseType;
import org.wolvitor.enums.SpeedType;

import static org.assertj.core.api.Assertions.assertThat;

class SpeedSenseCalculatorTest {

    private final SpeedSenseCalculator calculator = new SpeedSenseCalculator();

    @Test
    void withNoModificationsASpeedEntryResolvesToItsBaseValue() {
        SpeedEntry entry = new SpeedEntry();
        entry.setType(SpeedType.WALKING);
        entry.setBaseValue(30);

        assertThat(calculator.calculate(entry)).isEqualTo(30);
    }

    @Test
    void appliesABonusModificationToASpeedEntry() {
        SpeedEntry entry = new SpeedEntry();
        entry.setType(SpeedType.WALKING);
        entry.setBaseValue(30);
        SpeedModification longstrider = new SpeedModification();
        longstrider.setType(ModificationType.BONUS);
        longstrider.setValue(10);
        entry.getModifications().add(longstrider);

        assertThat(calculator.calculate(entry)).isEqualTo(40);
    }

    @Test
    void withNoModificationsASenseEntryResolvesToItsBaseValue() {
        SenseEntry entry = new SenseEntry();
        entry.setType(SenseType.DARKVISION);
        entry.setBaseValue(60);

        assertThat(calculator.calculate(entry)).isEqualTo(60);
    }

    @Test
    void anOverrideModificationReplacesASenseEntrysResult() {
        SenseEntry entry = new SenseEntry();
        entry.setType(SenseType.DARKVISION);
        entry.setBaseValue(60);
        SenseModification devilsSight = new SenseModification();
        devilsSight.setType(ModificationType.OVERRIDE);
        devilsSight.setValue(120);
        entry.getModifications().add(devilsSight);

        assertThat(calculator.calculate(entry)).isEqualTo(120);
    }
}
