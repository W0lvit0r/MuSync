package org.wolvitor.enums;

import java.util.Arrays;
import java.util.Optional;

// displayName is the exact PHB-style string D&D Beyond writes into the
// ProficienciesLang PDF blob's === ARMOR === section (confirmed against
// three real exports) -- fromDisplayName is how MUSYNC-120's importer maps
// a raw comma-split entry back to this enum.
public enum ArmorProficiency {
    HEAVY_ARMOR("Heavy Armor"),
    MEDIUM_ARMOR("Medium Armor"),
    LIGHT_ARMOR("Light Armor"),
    SHIELDS("Shields");

    private final String displayName;

    ArmorProficiency(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static Optional<ArmorProficiency> fromDisplayName(String name) {
        return Arrays.stream(values())
                .filter(v -> v.displayName.equalsIgnoreCase(name))
                .findFirst();
    }
}
