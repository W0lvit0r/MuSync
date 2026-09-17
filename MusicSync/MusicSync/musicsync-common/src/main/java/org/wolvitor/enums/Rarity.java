package org.wolvitor.enums;

import java.util.Arrays;
import java.util.Locale;

// Item rarity (MUSYNC-188). Replaces the free-text rarity catalog items used
// to have ("Common", "Very Rare", ...).
public enum Rarity {
    COMMON, UNCOMMON, RARE, VERY_RARE, LEGENDARY, ARTIFACT, UNKNOWN, VARIES;

    // Same rule as the V2 migration: trim, spaces to underscores, ignore case;
    // anything unrecognized (including null) is UNKNOWN.
    public static Rarity fromLabel(String label) {
        if (label == null) {
            return UNKNOWN;
        }
        String normalized = label.trim().replace(' ', '_').toUpperCase(Locale.ROOT);
        return Arrays.stream(values())
                .filter(rarity -> rarity.name().equals(normalized))
                .findFirst()
                .orElse(UNKNOWN);
    }
}
