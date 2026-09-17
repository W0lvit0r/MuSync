package org.wolvitor.enums;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.EnumSet;

import static org.assertj.core.api.Assertions.assertThat;

class WeaponTypeTest {

    @Test
    void thereIsOneWeaponTypePerIndividualWeaponProficiency() {
        EnumSet<WeaponProficiency> individual = EnumSet.allOf(WeaponProficiency.class);
        individual.remove(WeaponProficiency.SIMPLE_WEAPONS);
        individual.remove(WeaponProficiency.MARTIAL_WEAPONS);

        assertThat(WeaponType.values()).hasSize(37);
        assertThat(Arrays.stream(WeaponType.values()).map(WeaponType::toProficiency))
                .containsExactlyInAnyOrderElementsOf(individual);
    }

    @Test
    void nameAndDisplayNameMatchTheProficiency() {
        for (WeaponType type : WeaponType.values()) {
            assertThat(type.toProficiency().name()).isEqualTo(type.name());
            assertThat(type.getDisplayName()).isEqualTo(type.toProficiency().getDisplayName());
        }
        assertThat(WeaponType.CROSSBOW_LIGHT.getDisplayName()).isEqualTo("Crossbow, Light");
        assertThat(WeaponType.WAR_PICK.getDisplayName()).isEqualTo("War Pick");
    }

    @Test
    void fromDisplayNameIsCaseInsensitiveAndIgnoresGroups() {
        assertThat(WeaponType.fromDisplayName("crossbow, heavy")).contains(WeaponType.CROSSBOW_HEAVY);
        assertThat(WeaponType.fromDisplayName("Martial Weapons")).isEmpty();
        assertThat(WeaponType.fromDisplayName("Kusarigama")).isEmpty();
    }
}
