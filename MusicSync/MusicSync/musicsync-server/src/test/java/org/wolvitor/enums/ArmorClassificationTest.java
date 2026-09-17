package org.wolvitor.enums;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ArmorClassificationTest {

    @Test
    void mapsToTheMatchingArmorProficiency() {
        assertThat(ArmorClassification.LIGHT.toProficiency()).isEqualTo(ArmorProficiency.LIGHT_ARMOR);
        assertThat(ArmorClassification.MEDIUM.toProficiency()).isEqualTo(ArmorProficiency.MEDIUM_ARMOR);
        assertThat(ArmorClassification.HEAVY.toProficiency()).isEqualTo(ArmorProficiency.HEAVY_ARMOR);
        assertThat(ArmorClassification.SHIELD.toProficiency()).isEqualTo(ArmorProficiency.SHIELDS);
    }
}
