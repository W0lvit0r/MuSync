package org.wolvitor.CharacterSheet.utils;

import org.wolvitor.enums.ProficencyLevel;

// Shared D&D arithmetic used by both the Saving Throw and Skill import
// logic and calculators (MUSYNC-142, MUSYNC-145) -- kept in one place so
// the two stay in sync rather than each re-deriving the same formulas.
public final class CharacterMath {

    private CharacterMath() {
    }

    // Math.floorDiv, not plain `/` -- plain integer division truncates
    // toward zero (7-10)/2 = -1, but the standard D&D modifier for a score
    // of 7 is -2 (rounds down, toward negative infinity).
    public static int abilityModifier(int abilityScore) {
        return Math.floorDiv(abilityScore - 10, 2);
    }

    public static int proficiencyScaledBonus(ProficencyLevel level, int proficiencyBonus) {
        return switch (level) {
            case EXPERTISE -> proficiencyBonus * 2;
            case FULL -> proficiencyBonus;
            case HALF -> Math.floorDiv(proficiencyBonus, 2);
            case NONE -> 0;
        };
    }
}
