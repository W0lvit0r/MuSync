package org.wolvitor.enums;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

// displayName is the exact PHB-style string D&D Beyond writes into the
// ProficienciesLang PDF blob's === WEAPONS === section. Three entries
// (the light/hand/heavy crossbows) contain an internal comma by PHB
// naming convention -- MUSYNC-120's importer must phrase-match against
// BY_DESCENDING_LENGTH (longest first) rather than split the section on
// every comma, or those three names get shredded into orphan tokens.
public enum WeaponProficiency {
    MARTIAL_WEAPONS("Martial Weapons"),
    SIMPLE_WEAPONS("Simple Weapons"),
    CLUB("Club"),
    DAGGER("Dagger"),
    GREATCLUB("Greatclub"),
    HANDAXE("Handaxe"),
    JAVELIN("Javelin"),
    LIGHT_HAMMER("Light Hammer"),
    MACE("Mace"),
    QUARTERSTAFF("Quarterstaff"),
    SICKLE("Sickle"),
    SPEAR("Spear"),
    CROSSBOW_LIGHT("Crossbow, Light"),
    DART("Dart"),
    SHORTBOW("Shortbow"),
    SLING("Sling"),
    BATTLEAXE("Battleaxe"),
    FLAIL("Flail"),
    GLAIVE("Glaive"),
    GREATAXE("Greataxe"),
    GREATSWORD("Greatsword"),
    HALBERD("Halberd"),
    LANCE("Lance"),
    LONGSWORD("Longsword"),
    MAUL("Maul"),
    MORNINGSTAR("Morningstar"),
    PIKE("Pike"),
    RAPIER("Rapier"),
    SCIMITAR("Scimitar"),
    SHORTSWORD("Shortsword"),
    TRIDENT("Trident"),
    WAR_PICK("War Pick"),
    WARHAMMER("Warhammer"),
    WHIP("Whip"),
    BLOWGUN("Blowgun"),
    CROSSBOW_HAND("Crossbow, Hand"),
    CROSSBOW_HEAVY("Crossbow, Heavy"),
    LONGBOW("Longbow"),
    NET("Net");

    private final String displayName;

    WeaponProficiency(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static Optional<WeaponProficiency> fromDisplayName(String name) {
        return Arrays.stream(values())
                .filter(v -> v.displayName.equalsIgnoreCase(name))
                .findFirst();
    }

    // Longest display name first, so a greedy prefix scan tries
    // "Crossbow, Light" before any shorter phrase could accidentally
    // consume part of it.
    public static List<WeaponProficiency> byDescendingDisplayNameLength() {
        return Arrays.stream(values())
                .sorted(Comparator.comparingInt((WeaponProficiency v) -> v.displayName.length()).reversed())
                .toList();
    }
}
