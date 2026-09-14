package org.wolvitor.Modifications.engine;

import org.wolvitor.Modifications.entities.Modification;
import org.wolvitor.enums.ModificationType;

import java.util.Comparator;
import java.util.List;

// Resolves Base-Value + List<Modification> into a final value, identically
// for every adjustable value type in the epic. Deliberately has no
// JPA/Character knowledge -- a domain calculator (CharacterValueCalculator,
// SpeedSenseCalculator, SavingThrowCalculator, SkillCalculator) folds any
// extra domain-specific additive term (e.g. a Saving Throw's proficiency
// bonus) into `baseValue` before calling resolve.
public final class ModificationCalculator {

    private ModificationCalculator() {
    }

    public static int resolve(int baseValue, List<? extends Modification> modifications) {
        List<? extends Modification> overrides = byType(modifications, ModificationType.OVERRIDE);
        if (!overrides.isEmpty()) {
            return highestValue(overrides);
        }

        List<? extends Modification> setBases = byType(modifications, ModificationType.SET_BASE);
        int effectiveBase = setBases.isEmpty() ? baseValue : highestValue(setBases);

        int bonusSum = byType(modifications, ModificationType.BONUS).stream()
                .mapToInt(Modification::getValue)
                .sum();

        return effectiveBase + bonusSum;
    }

    private static List<? extends Modification> byType(List<? extends Modification> modifications, ModificationType type) {
        return modifications.stream().filter(m -> m.getType() == type).toList();
    }

    private static int highestValue(List<? extends Modification> modifications) {
        return modifications.stream()
                .max(Comparator.comparingInt(Modification::getValue))
                .map(Modification::getValue)
                .orElseThrow();
    }
}
