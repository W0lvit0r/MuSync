package org.wolvitor.enums;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class ArmorTypeTest {

    @Test
    void displayNamesAreDndBeyondsItemNames() {
        assertThat(Arrays.stream(ArmorType.values()).map(ArmorType::getDisplayName)).containsExactly(
                "Padded", "Leather", "Studded Leather", "Hide", "Chain Shirt", "Scale Mail",
                "Breastplate", "Half Plate", "Ring Mail", "Chain Mail", "Splint", "Plate", "Shield");
    }

    @Test
    void fromDisplayNameIsCaseInsensitive() {
        assertThat(ArmorType.fromDisplayName("studded leather")).contains(ArmorType.STUDDED_LEATHER);
        assertThat(ArmorType.fromDisplayName("Chain Mail")).contains(ArmorType.CHAIN_MAIL);
        assertThat(ArmorType.fromDisplayName("Leather Armor")).isEmpty();
    }
}
