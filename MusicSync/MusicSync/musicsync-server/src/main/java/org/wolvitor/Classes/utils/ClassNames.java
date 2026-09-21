package org.wolvitor.Classes.utils;

import java.util.Locale;
import java.util.function.Predicate;

// One place for the class-name rules (class-model-merge D1): names compare
// case-insensitively and trimmed, the same as lower(trim(name)) in V28's
// indexes, and a homebrew class may not reuse a global class's name.
public final class ClassNames {

    private ClassNames() {
    }

    public static String normalize(String name) {
        return name == null ? null : name.trim().toLowerCase(Locale.ROOT);
    }

    // "<Name> (Homebrew)", then "(Homebrew 2)", "(Homebrew 3)"... until the
    // predicate (given a normalized candidate) says it is free.
    public static String homebrewName(String baseName, Predicate<String> takenNormalized) {
        String base = baseName.trim();
        String candidate = base + " (Homebrew)";
        int n = 1;
        while (takenNormalized.test(normalize(candidate))) {
            n++;
            candidate = base + " (Homebrew " + n + ")";
        }
        return candidate;
    }

    // "<Name> (2)", "(3)"... for same-campaign duplicates that aren't global names.
    public static String numberedName(String baseName, Predicate<String> takenNormalized) {
        String base = baseName.trim();
        int n = 2;
        String candidate = base + " (" + n + ")";
        while (takenNormalized.test(normalize(candidate))) {
            n++;
            candidate = base + " (" + n + ")";
        }
        return candidate;
    }
}
