package org.wolvitor.CharacterSheet.services;

import org.springframework.stereotype.Service;
import org.wolvitor.CharacterSheet.entities.SenseEntry;
import org.wolvitor.CharacterSheet.entities.SpeedEntry;
import org.wolvitor.Modifications.engine.ModificationCalculator;

@Service
public class SpeedSenseCalculator {

    public int calculate(SpeedEntry entry) {
        Integer baseValue = entry.getBaseValue();
        return ModificationCalculator.resolve(baseValue == null ? 0 : baseValue, entry.getModifications());
    }

    public int calculate(SenseEntry entry) {
        Integer baseValue = entry.getBaseValue();
        return ModificationCalculator.resolve(baseValue == null ? 0 : baseValue, entry.getModifications());
    }
}
