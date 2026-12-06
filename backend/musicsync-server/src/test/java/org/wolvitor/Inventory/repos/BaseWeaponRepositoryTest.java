package org.wolvitor.Inventory.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.wolvitor.Inventory.entities.BaseWeapon;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.WeaponProperty;
import org.wolvitor.enums.WeaponType;

import java.math.BigDecimal;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class BaseWeaponRepositoryTest {

    @Autowired
    private BaseWeaponRepository baseWeaponRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void savesAndFindsBaseWeaponWithPropertiesAndVersatileDamage() {
        baseWeaponRepository.save(new BaseWeapon(null, WeaponType.SPEAR, false, false,
                DamageDie.D6, 1, null, DamageTypes.PIERCING,
                Set.of(WeaponProperty.THROWN, WeaponProperty.VERSATILE),
                20, 60, DamageDie.D8, 1, 3.0, new BigDecimal("1.00")));
        entityManager.flush();
        entityManager.clear();

        BaseWeapon spear = baseWeaponRepository.findByWeaponType(WeaponType.SPEAR).orElseThrow();
        assertThat(spear.isMartial()).isFalse();
        assertThat(spear.isRanged()).isFalse();
        assertThat(spear.getDamageDie()).isEqualTo(DamageDie.D6);
        assertThat(spear.getDamageAmount()).isEqualTo(1);
        assertThat(spear.getDamageFlat()).isNull();
        assertThat(spear.getDamageType()).isEqualTo(DamageTypes.PIERCING);
        assertThat(spear.getProperties()).containsExactlyInAnyOrder(WeaponProperty.THROWN, WeaponProperty.VERSATILE);
        assertThat(spear.getNormalRange()).isEqualTo(20);
        assertThat(spear.getLongRange()).isEqualTo(60);
        assertThat(spear.getVersatileDie()).isEqualTo(DamageDie.D8);
        assertThat(spear.getVersatileAmount()).isEqualTo(1);
        assertThat(spear.getValue()).isEqualByComparingTo("1.00");
    }

    @Test
    void savesAWeaponWithoutDamage() {
        baseWeaponRepository.save(new BaseWeapon(null, WeaponType.NET, true, true,
                DamageDie.NONE, 0, null, null,
                Set.of(WeaponProperty.SPECIAL, WeaponProperty.THROWN),
                5, 15, null, null, 3.0, new BigDecimal("1.00")));
        entityManager.flush();
        entityManager.clear();

        BaseWeapon net = baseWeaponRepository.findByWeaponType(WeaponType.NET).orElseThrow();
        assertThat(net.getDamageType()).isNull();
        assertThat(net.getVersatileDie()).isNull();
        assertThat(baseWeaponRepository.findAllByOrderByIdAsc()).hasSize(1);
    }
}
