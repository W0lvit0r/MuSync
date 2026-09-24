package org.wolvitor.Classes.services;

import org.wolvitor.enums.ArmorProficiency;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.ToolProficiency;
import org.wolvitor.enums.WeaponProficiency;

import java.util.Arrays;

// Feats D9/D15: the prerequisite rules. Task 6 adds the evaluation against
// an imported character.
public final class FeatPrerequisites {

    private FeatPrerequisites() {
    }

    // D9: a PROFICIENCY prerequisite names a constant of its category's enum.
    public static boolean isProficiency(ProficiencyCategory category, String value) {
        if (category == null || value == null) {
            return false;
        }
        Enum<?>[] constants = switch (category) {
            case ARMOR -> ArmorProficiency.values();
            case WEAPON -> WeaponProficiency.values();
            case TOOL -> ToolProficiency.values();
        };
        return Arrays.stream(constants).anyMatch(constant -> constant.name().equals(value));
    }
}
