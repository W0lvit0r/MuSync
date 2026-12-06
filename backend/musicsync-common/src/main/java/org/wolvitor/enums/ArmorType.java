package org.wolvitor.enums;

import java.util.Arrays;
import java.util.Optional;

// One entry per SRD armor (MUSYNC-188). displayName is D&D Beyond's exact
// item name -- the seeded global armor items use it, and the character
// import matches equipment rows against it. SHIELD exists but isn't seeded
// or offered yet (shields are deferred).
public enum ArmorType {
    PADDED("Padded"),
    LEATHER("Leather"),
    STUDDED_LEATHER("Studded Leather"),
    HIDE("Hide"),
    CHAIN_SHIRT("Chain Shirt"),
    SCALE_MAIL("Scale Mail"),
    BREASTPLATE("Breastplate"),
    HALF_PLATE("Half Plate"),
    RING_MAIL("Ring Mail"),
    CHAIN_MAIL("Chain Mail"),
    SPLINT("Splint"),
    PLATE("Plate"),
    SHIELD("Shield");

    private final String displayName;

    ArmorType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static Optional<ArmorType> fromDisplayName(String name) {
        return Arrays.stream(values())
                .filter(v -> v.displayName.equalsIgnoreCase(name))
                .findFirst();
    }
}
