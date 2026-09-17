package org.wolvitor.Inventory.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.Inventory.entities.BaseArmor;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ArmorClassification;
import org.wolvitor.enums.ArmorType;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class BaseArmorRepositoryTest {

    @Autowired
    private BaseArmorRepository baseArmorRepository;

    @Test
    void savesAndFindsBaseArmorByType() {
        baseArmorRepository.save(new BaseArmor(null, ArmorType.HIDE, ArmorClassification.MEDIUM,
                12, Ability.DEX, 2, 0, null, false, 12.0, new BigDecimal("10.00")));
        baseArmorRepository.save(new BaseArmor(null, ArmorType.PLATE, ArmorClassification.HEAVY,
                18, null, null, 0, 15, true, 65.0, new BigDecimal("1500.00")));

        BaseArmor hide = baseArmorRepository.findByArmorType(ArmorType.HIDE).orElseThrow();
        assertThat(hide.getClassification()).isEqualTo(ArmorClassification.MEDIUM);
        assertThat(hide.getBaseAc()).isEqualTo(12);
        assertThat(hide.getAbility()).isEqualTo(Ability.DEX);
        assertThat(hide.getMaxAbilityBonus()).isEqualTo(2);
        assertThat(hide.getStrRequirement()).isNull();
        assertThat(hide.isStealthDisadvantage()).isFalse();
        assertThat(hide.getValue()).isEqualByComparingTo("10.00");

        BaseArmor plate = baseArmorRepository.findByArmorType(ArmorType.PLATE).orElseThrow();
        assertThat(plate.getAbility()).isNull();
        assertThat(plate.getMaxAbilityBonus()).isNull();
        assertThat(plate.getStrRequirement()).isEqualTo(15);
        assertThat(plate.isStealthDisadvantage()).isTrue();

        assertThat(baseArmorRepository.findAllByOrderByIdAsc())
                .extracting(BaseArmor::getArmorType)
                .containsExactly(ArmorType.HIDE, ArmorType.PLATE);
        assertThat(baseArmorRepository.findByArmorType(ArmorType.SHIELD)).isEmpty();
    }
}
