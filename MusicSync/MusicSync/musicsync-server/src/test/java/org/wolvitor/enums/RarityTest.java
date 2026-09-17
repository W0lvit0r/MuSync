package org.wolvitor.enums;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RarityTest {

    @Test
    void fromLabelMapsTheOldFreeTextLabels() {
        assertThat(Rarity.fromLabel("Common")).isEqualTo(Rarity.COMMON);
        assertThat(Rarity.fromLabel("Uncommon")).isEqualTo(Rarity.UNCOMMON);
        assertThat(Rarity.fromLabel("Rare")).isEqualTo(Rarity.RARE);
        assertThat(Rarity.fromLabel("Very Rare")).isEqualTo(Rarity.VERY_RARE);
        assertThat(Rarity.fromLabel("Legendary")).isEqualTo(Rarity.LEGENDARY);
        assertThat(Rarity.fromLabel("Artifact")).isEqualTo(Rarity.ARTIFACT);
        assertThat(Rarity.fromLabel("Varies")).isEqualTo(Rarity.VARIES);
    }

    @Test
    void fromLabelIgnoresCaseSurroundingSpacesAndAcceptsEnumNames() {
        assertThat(Rarity.fromLabel("  very rare ")).isEqualTo(Rarity.VERY_RARE);
        assertThat(Rarity.fromLabel("VERY_RARE")).isEqualTo(Rarity.VERY_RARE);
        assertThat(Rarity.fromLabel("legendary")).isEqualTo(Rarity.LEGENDARY);
    }

    @Test
    void fromLabelFallsBackToUnknown() {
        assertThat(Rarity.fromLabel(null)).isEqualTo(Rarity.UNKNOWN);
        assertThat(Rarity.fromLabel("")).isEqualTo(Rarity.UNKNOWN);
        assertThat(Rarity.fromLabel("Mythic")).isEqualTo(Rarity.UNKNOWN);
    }
}
