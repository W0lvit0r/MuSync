package org.wolvitor.enums;

import java.util.Arrays;
import java.util.Optional;

// One entry per SRD weapon (MUSYNC-188): every WeaponProficiency except the
// SIMPLE_WEAPONS / MARTIAL_WEAPONS groups, with the same constant names.
// The display name is taken from the proficiency, which already holds
// D&D Beyond's exact spelling (e.g. "Crossbow, Light").
public enum WeaponType {
    CLUB, DAGGER, GREATCLUB, HANDAXE, JAVELIN, LIGHT_HAMMER, MACE, QUARTERSTAFF, SICKLE, SPEAR,
    CROSSBOW_LIGHT, DART, SHORTBOW, SLING,
    BATTLEAXE, FLAIL, GLAIVE, GREATAXE, GREATSWORD, HALBERD, LANCE, LONGSWORD, MAUL, MORNINGSTAR,
    PIKE, RAPIER, SCIMITAR, SHORTSWORD, TRIDENT, WAR_PICK, WARHAMMER, WHIP,
    BLOWGUN, CROSSBOW_HAND, CROSSBOW_HEAVY, LONGBOW, NET;

    public WeaponProficiency toProficiency() {
        return WeaponProficiency.valueOf(name());
    }

    public String getDisplayName() {
        return toProficiency().getDisplayName();
    }

    public static Optional<WeaponType> fromDisplayName(String name) {
        return Arrays.stream(values())
                .filter(v -> v.getDisplayName().equalsIgnoreCase(name))
                .findFirst();
    }
}
