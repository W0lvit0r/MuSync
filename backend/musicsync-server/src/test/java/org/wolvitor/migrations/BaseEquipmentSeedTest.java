package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.wolvitor.Inventory.entities.BaseArmor;
import org.wolvitor.Inventory.entities.BaseWeapon;
import org.wolvitor.Inventory.repos.BaseArmorRepository;
import org.wolvitor.Inventory.repos.BaseWeaponRepository;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ArmorClassification;
import org.wolvitor.enums.ArmorType;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.WeaponProperty;
import org.wolvitor.enums.WeaponType;

import java.util.Arrays;
import java.util.EnumSet;

import static org.assertj.core.api.Assertions.assertThat;

// V5/V6 (MUSYNC-207/208): SRD 5.1 base armor and base weapons.
class BaseEquipmentSeedTest extends PostgresMigrationTestBase {

    @Autowired
    private BaseArmorRepository baseArmorRepository;

    @Autowired
    private BaseWeaponRepository baseWeaponRepository;

    @Test
    void seedsEveryArmorExceptShield() {
        EnumSet<ArmorType> expected = EnumSet.allOf(ArmorType.class);
        expected.remove(ArmorType.SHIELD);

        assertThat(baseArmorRepository.findAll())
                .hasSize(12)
                .extracting(BaseArmor::getArmorType)
                .containsExactlyInAnyOrderElementsOf(expected);
    }

    @Test
    void armorSpotValues() {
        BaseArmor padded = baseArmorRepository.findByArmorType(ArmorType.PADDED).orElseThrow();
        assertThat(padded.getClassification()).isEqualTo(ArmorClassification.LIGHT);
        assertThat(padded.getBaseAc()).isEqualTo(11);
        assertThat(padded.getAbility()).isEqualTo(Ability.DEX);
        assertThat(padded.getMaxAbilityBonus()).isNull();
        assertThat(padded.isStealthDisadvantage()).isTrue();
        assertThat(padded.getValue()).isEqualByComparingTo("5");

        BaseArmor hide = baseArmorRepository.findByArmorType(ArmorType.HIDE).orElseThrow();
        assertThat(hide.getClassification()).isEqualTo(ArmorClassification.MEDIUM);
        assertThat(hide.getMaxAbilityBonus()).isEqualTo(2);
        assertThat(hide.isStealthDisadvantage()).isFalse();

        BaseArmor chainMail = baseArmorRepository.findByArmorType(ArmorType.CHAIN_MAIL).orElseThrow();
        assertThat(chainMail.getBaseAc()).isEqualTo(16);
        assertThat(chainMail.getAbility()).isNull();
        assertThat(chainMail.getStrRequirement()).isEqualTo(13);
        assertThat(chainMail.getWeight()).isEqualTo(55.0);

        BaseArmor plate = baseArmorRepository.findByArmorType(ArmorType.PLATE).orElseThrow();
        assertThat(plate.getClassification()).isEqualTo(ArmorClassification.HEAVY);
        assertThat(plate.getBaseAc()).isEqualTo(18);
        assertThat(plate.getAbility()).isNull();
        assertThat(plate.getStrRequirement()).isEqualTo(15);
        assertThat(plate.isStealthDisadvantage()).isTrue();
        assertThat(plate.getWeight()).isEqualTo(65.0);
        assertThat(plate.getValue()).isEqualByComparingTo("1500");

        assertThat(baseArmorRepository.findAll()).allSatisfy(armor -> assertThat(armor.getFlatBonus()).isZero());
    }

    @Test
    void seedsEveryWeaponType() {
        assertThat(baseWeaponRepository.findAll())
                .hasSize(37)
                .extracting(BaseWeapon::getWeaponType)
                .containsExactlyInAnyOrder(WeaponType.values());
    }

    @Test
    void weaponGroupsFollowTheSrdTables() {
        assertThat(Arrays.stream(new WeaponType[]{WeaponType.CLUB, WeaponType.DAGGER, WeaponType.SPEAR}))
                .allSatisfy(type -> {
                    BaseWeapon weapon = baseWeaponRepository.findByWeaponType(type).orElseThrow();
                    assertThat(weapon.isMartial()).isFalse();
                    assertThat(weapon.isRanged()).isFalse();
                });
        BaseWeapon lightCrossbow = baseWeaponRepository.findByWeaponType(WeaponType.CROSSBOW_LIGHT).orElseThrow();
        assertThat(lightCrossbow.isMartial()).isFalse();
        assertThat(lightCrossbow.isRanged()).isTrue();
        BaseWeapon whip = baseWeaponRepository.findByWeaponType(WeaponType.WHIP).orElseThrow();
        assertThat(whip.isMartial()).isTrue();
        assertThat(whip.isRanged()).isFalse();
        BaseWeapon longbow = baseWeaponRepository.findByWeaponType(WeaponType.LONGBOW).orElseThrow();
        assertThat(longbow.isMartial()).isTrue();
        assertThat(longbow.isRanged()).isTrue();
    }

    @Test
    void weaponSpotValues() {
        BaseWeapon longsword = baseWeaponRepository.findByWeaponType(WeaponType.LONGSWORD).orElseThrow();
        assertThat(longsword.getDamageDie()).isEqualTo(DamageDie.D8);
        assertThat(longsword.getDamageAmount()).isEqualTo(1);
        assertThat(longsword.getDamageType()).isEqualTo(DamageTypes.SLASHING);
        assertThat(longsword.getProperties()).containsExactly(WeaponProperty.VERSATILE);
        assertThat(longsword.getVersatileDie()).isEqualTo(DamageDie.D10);
        assertThat(longsword.getVersatileAmount()).isEqualTo(1);
        assertThat(longsword.getValue()).isEqualByComparingTo("15");

        BaseWeapon greatsword = baseWeaponRepository.findByWeaponType(WeaponType.GREATSWORD).orElseThrow();
        assertThat(greatsword.getDamageAmount()).isEqualTo(2);
        assertThat(greatsword.getDamageDie()).isEqualTo(DamageDie.D6);
        assertThat(greatsword.getProperties())
                .containsExactlyInAnyOrder(WeaponProperty.HEAVY, WeaponProperty.TWO_HANDED);

        BaseWeapon dagger = baseWeaponRepository.findByWeaponType(WeaponType.DAGGER).orElseThrow();
        assertThat(dagger.getProperties())
                .containsExactlyInAnyOrder(WeaponProperty.FINESSE, WeaponProperty.LIGHT, WeaponProperty.THROWN);
        assertThat(dagger.getNormalRange()).isEqualTo(20);
        assertThat(dagger.getLongRange()).isEqualTo(60);

        BaseWeapon heavyCrossbow = baseWeaponRepository.findByWeaponType(WeaponType.CROSSBOW_HEAVY).orElseThrow();
        assertThat(heavyCrossbow.getNormalRange()).isEqualTo(100);
        assertThat(heavyCrossbow.getLongRange()).isEqualTo(400);
        assertThat(heavyCrossbow.getWeight()).isEqualTo(18.0);
        assertThat(heavyCrossbow.getProperties()).containsExactlyInAnyOrder(
                WeaponProperty.AMMUNITION, WeaponProperty.HEAVY, WeaponProperty.LOADING, WeaponProperty.TWO_HANDED);

        BaseWeapon dart = baseWeaponRepository.findByWeaponType(WeaponType.DART).orElseThrow();
        assertThat(dart.getWeight()).isEqualTo(0.25);
        assertThat(dart.getValue()).isEqualByComparingTo("0.05");

        BaseWeapon blowgun = baseWeaponRepository.findByWeaponType(WeaponType.BLOWGUN).orElseThrow();
        assertThat(blowgun.getDamageDie()).isEqualTo(DamageDie.NONE);
        assertThat(blowgun.getDamageAmount()).isZero();
        assertThat(blowgun.getDamageFlat()).isEqualTo(1);
        assertThat(blowgun.getDamageType()).isEqualTo(DamageTypes.PIERCING);

        BaseWeapon net = baseWeaponRepository.findByWeaponType(WeaponType.NET).orElseThrow();
        assertThat(net.getDamageType()).isNull();
        assertThat(net.getDamageFlat()).isNull();
        assertThat(net.getNormalRange()).isEqualTo(5);
        assertThat(net.getLongRange()).isEqualTo(15);

        BaseWeapon mace = baseWeaponRepository.findByWeaponType(WeaponType.MACE).orElseThrow();
        assertThat(mace.getProperties()).isEmpty();
        assertThat(mace.getNormalRange()).isNull();
    }
}
