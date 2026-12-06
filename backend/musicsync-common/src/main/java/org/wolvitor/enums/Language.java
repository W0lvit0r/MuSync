package org.wolvitor.enums;

import java.util.Arrays;
import java.util.Optional;

// displayName is the exact PHB-style string D&D Beyond writes into the
// ProficienciesLang PDF blob's === LANGUAGES === section (confirmed
// against real exports). LANGUAGES is always the last section present in
// every real export seen so far -- the section the truncation check in
// InventoryProficienciesImporter is most likely to actually fire against.
public enum Language {
    COMMON("Common"),
    DWARVISH("Dwarvish"),
    ELVISH("Elvish"),
    GIANT("Giant"),
    GNOMISH("Gnomish"),
    GOBLIN("Goblin"),
    HALFLING("Halfling"),
    ORC("Orc"),
    ABYSSAL("Abyssal"),
    CELESTIAL("Celestial"),
    DEEP_SPEECH("Deep Speech"),
    DRACONIC("Draconic"),
    INFERNAL("Infernal"),
    PRIMORDIAL("Primordial"),
    SYLVAN("Sylvan"),
    UNDERCOMMON("Undercommon"),
    DRUIDIC("Druidic"),
    THIEVES_CANT("Thieves' Cant");

    private final String displayName;

    Language(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static Optional<Language> fromDisplayName(String name) {
        return Arrays.stream(values())
                .filter(v -> v.displayName.equalsIgnoreCase(name))
                .findFirst();
    }
}
