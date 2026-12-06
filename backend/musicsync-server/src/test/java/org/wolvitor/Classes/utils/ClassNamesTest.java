package org.wolvitor.Classes.utils;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ClassNamesTest {

    @Test
    void normalizeTrimsAndLowerCases() {
        assertThat(ClassNames.normalize("  ClEric ")).isEqualTo("cleric");
        assertThat(ClassNames.normalize(null)).isNull();
    }

    @Test
    void homebrewNameFallsBackToNumberedVariants() {
        assertThat(ClassNames.homebrewName(" Cleric ", n -> false)).isEqualTo("Cleric (Homebrew)");
        Set<String> taken = Set.of("cleric (homebrew)", "cleric (homebrew 2)");
        assertThat(ClassNames.homebrewName("Cleric", taken::contains)).isEqualTo("Cleric (Homebrew 3)");
    }

    @Test
    void numberedNameStartsAtTwo() {
        assertThat(ClassNames.numberedName("Runeblade", Set.of("runeblade (2)")::contains)).isEqualTo("Runeblade (3)");
    }
}
