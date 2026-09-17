package org.wolvitor.Inventory.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.Inventory.entities.BaseArmor;
import org.wolvitor.Inventory.entities.BaseWeapon;
import org.wolvitor.Inventory.entities.ItemArmorStats;
import org.wolvitor.Inventory.entities.ItemWeaponStats;
import org.wolvitor.Inventory.entities.WeaponDamage;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.dtos.Inventory.ArmorStatsRequestDTO;
import org.wolvitor.dtos.Inventory.CatalogItemRequestDTO;
import org.wolvitor.dtos.Inventory.WeaponStatsRequestDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ArmorClassification;
import org.wolvitor.enums.ArmorType;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.ItemCategory;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;
import org.wolvitor.enums.WeaponProperty;
import org.wolvitor.enums.WeaponType;

import java.math.BigDecimal;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class CatalogItemValidatorTest {

    private static CatalogItem generalItem() {
        return new CatalogItem(null, "Rope", null, ItemType.GEAR, Rarity.COMMON, 10.0);
    }

    private static CatalogItem armorItem() {
        CatalogItem item = new CatalogItem();
        item.setName("Hide of the Bear");
        item.setCategory(ItemCategory.ARMOR);
        item.setRarity(Rarity.RARE);
        item.setArmorStats(CatalogItemMerger.armorStatsFrom(new BaseArmor(3L, ArmorType.HIDE,
                ArmorClassification.MEDIUM, 12, Ability.DEX, 2, 0, null, false, 12.0, new BigDecimal("10.00"))));
        return item;
    }

    private static CatalogItem weaponItem() {
        CatalogItem item = new CatalogItem();
        item.setName("Flame Tongue");
        item.setCategory(ItemCategory.WEAPON);
        item.setRarity(Rarity.RARE);
        item.setWeaponStats(CatalogItemMerger.weaponStatsFrom(new BaseWeapon(22L, WeaponType.LONGSWORD, true, false,
                DamageDie.D8, 1, null, DamageTypes.SLASHING, Set.of(WeaponProperty.VERSATILE), null, null,
                DamageDie.D10, 1, 3.0, new BigDecimal("15.00"))));
        return item;
    }

    // --- request shape ---

    @Test
    void requestShapeNeedsACategory() {
        assertThat(CatalogItemValidator.validateRequestShape(null, new CatalogItemRequestDTO()))
                .isEqualTo("category is required");
    }

    @Test
    void generalItemRequestsRejectArmorAndWeaponParts() {
        CatalogItemRequestDTO withArmor = new CatalogItemRequestDTO();
        withArmor.setArmor(new ArmorStatsRequestDTO());
        CatalogItemRequestDTO withWeapon = new CatalogItemRequestDTO();
        withWeapon.setWeapon(new WeaponStatsRequestDTO());

        assertThat(CatalogItemValidator.validateRequestShape(ItemCategory.GENERAL_ITEM, withArmor))
                .isEqualTo("armor fields are only allowed for ARMOR items");
        assertThat(CatalogItemValidator.validateRequestShape(ItemCategory.GENERAL_ITEM, withWeapon))
                .isEqualTo("weapon fields are only allowed for WEAPON items");
    }

    @Test
    void armorRequestsRejectWeaponPartsAndItemType() {
        CatalogItemRequestDTO withWeapon = new CatalogItemRequestDTO();
        withWeapon.setWeapon(new WeaponStatsRequestDTO());
        CatalogItemRequestDTO withItemType = new CatalogItemRequestDTO();
        withItemType.setItemType(ItemType.GEAR);

        assertThat(CatalogItemValidator.validateRequestShape(ItemCategory.ARMOR, withWeapon))
                .isEqualTo("weapon fields are only allowed for WEAPON items");
        assertThat(CatalogItemValidator.validateRequestShape(ItemCategory.ARMOR, withItemType))
                .isEqualTo("itemType is only allowed for GENERAL_ITEM items");
        assertThat(CatalogItemValidator.validateRequestShape(ItemCategory.ARMOR, new CatalogItemRequestDTO()))
                .isNull();
    }

    @Test
    void weaponRequestsRejectArmorPartsAndItemType() {
        CatalogItemRequestDTO withArmor = new CatalogItemRequestDTO();
        withArmor.setArmor(new ArmorStatsRequestDTO());
        CatalogItemRequestDTO withItemType = new CatalogItemRequestDTO();
        withItemType.setItemType(ItemType.GEAR);

        assertThat(CatalogItemValidator.validateRequestShape(ItemCategory.WEAPON, withArmor))
                .isEqualTo("armor fields are only allowed for ARMOR items");
        assertThat(CatalogItemValidator.validateRequestShape(ItemCategory.WEAPON, withItemType))
                .isEqualTo("itemType is only allowed for GENERAL_ITEM items");
    }

    // --- common fields ---

    @Test
    void validItemsPass() {
        assertThat(CatalogItemValidator.validate(generalItem())).isNull();
        assertThat(CatalogItemValidator.validate(armorItem())).isNull();
        assertThat(CatalogItemValidator.validate(weaponItem())).isNull();
    }

    @Test
    void nameCategoryAndRarityAreRequired() {
        CatalogItem blankName = generalItem();
        blankName.setName("  ");
        CatalogItem noCategory = generalItem();
        noCategory.setCategory(null);
        CatalogItem noRarity = generalItem();
        noRarity.setRarity(null);

        assertThat(CatalogItemValidator.validate(blankName)).isEqualTo("name is required");
        assertThat(CatalogItemValidator.validate(noCategory)).isEqualTo("category is required");
        assertThat(CatalogItemValidator.validate(noRarity)).isEqualTo("rarity is required");
    }

    @Test
    void weightAndValueMustBeValid() {
        CatalogItem negativeWeight = generalItem();
        negativeWeight.setWeight(-0.5);
        CatalogItem negativeValue = generalItem();
        negativeValue.setValue(new BigDecimal("-1"));
        CatalogItem tooPrecise = generalItem();
        tooPrecise.setValue(new BigDecimal("0.005"));
        CatalogItem tooLarge = generalItem();
        tooLarge.setValue(new BigDecimal("100000000"));
        CatalogItem trailingZeros = generalItem();
        trailingZeros.setValue(new BigDecimal("12.500"));

        assertThat(CatalogItemValidator.validate(negativeWeight)).isEqualTo("weight must not be negative");
        assertThat(CatalogItemValidator.validate(negativeValue)).isEqualTo("value must not be negative");
        assertThat(CatalogItemValidator.validate(tooPrecise)).isEqualTo("value can have at most 2 decimal places");
        assertThat(CatalogItemValidator.validate(tooLarge)).isEqualTo("value must be less than 100000000");
        assertThat(CatalogItemValidator.validate(trailingZeros)).isNull();
    }

    // --- general items ---

    @Test
    void generalItemsNeedAnItemTypeAndNoStats() {
        CatalogItem noType = generalItem();
        noType.setItemType(null);
        CatalogItem withArmor = generalItem();
        withArmor.setArmorStats(armorItem().getArmorStats());
        CatalogItem withWeapon = generalItem();
        withWeapon.setWeaponStats(weaponItem().getWeaponStats());

        assertThat(CatalogItemValidator.validate(noType)).isEqualTo("itemType is required for GENERAL_ITEM items");
        assertThat(CatalogItemValidator.validate(withArmor)).isEqualTo("armor fields are only allowed for ARMOR items");
        assertThat(CatalogItemValidator.validate(withWeapon)).isEqualTo("weapon fields are only allowed for WEAPON items");
    }

    // --- armor ---

    @Test
    void armorNeedsABaseArmorAndNoOtherSubClassification() {
        CatalogItem noStats = armorItem();
        noStats.setArmorStats(null);
        CatalogItem withType = armorItem();
        withType.setItemType(ItemType.GEAR);
        CatalogItem withWeapon = armorItem();
        withWeapon.setWeaponStats(weaponItem().getWeaponStats());

        assertThat(CatalogItemValidator.validate(noStats)).isEqualTo("baseArmorId is required for ARMOR items");
        assertThat(CatalogItemValidator.validate(withType)).isEqualTo("itemType is only allowed for GENERAL_ITEM items");
        assertThat(CatalogItemValidator.validate(withWeapon)).isEqualTo("weapon fields are only allowed for WEAPON items");
    }

    @Test
    void shieldsAreRejected() {
        CatalogItem shield = armorItem();
        shield.getArmorStats().setBaseArmor(new BaseArmor(13L, ArmorType.SHIELD, ArmorClassification.SHIELD, 2,
                null, null, 0, null, false, 6.0, new BigDecimal("10.00")));

        assertThat(CatalogItemValidator.validate(shield)).isEqualTo("shields are not supported yet");
    }

    @Test
    void armorNumbersMustNotBeNegative() {
        CatalogItem negativeAc = armorItem();
        negativeAc.getArmorStats().setBaseAc(-1);
        CatalogItem negativeMax = armorItem();
        negativeMax.getArmorStats().setMaxAbilityBonus(-1);
        CatalogItem negativeStr = armorItem();
        negativeStr.getArmorStats().setStrRequirement(-1);

        assertThat(CatalogItemValidator.validate(negativeAc)).isEqualTo("baseAC must not be negative");
        assertThat(CatalogItemValidator.validate(negativeMax)).isEqualTo("maxAbilityBonus must not be negative");
        assertThat(CatalogItemValidator.validate(negativeStr)).isEqualTo("strRequirement must not be negative");
    }

    // --- weapons ---

    @Test
    void weaponNeedsABaseWeaponAnAttackAbilityAndNoOtherSubClassification() {
        CatalogItem noStats = weaponItem();
        noStats.setWeaponStats(null);
        CatalogItem noAbility = weaponItem();
        noAbility.getWeaponStats().setAttackAbility(null);
        CatalogItem withType = weaponItem();
        withType.setItemType(ItemType.GEAR);
        CatalogItem withArmor = weaponItem();
        withArmor.setArmorStats(armorItem().getArmorStats());

        assertThat(CatalogItemValidator.validate(noStats)).isEqualTo("baseWeaponId is required for WEAPON items");
        assertThat(CatalogItemValidator.validate(noAbility)).isEqualTo("attackAbility is required for WEAPON items");
        assertThat(CatalogItemValidator.validate(withType)).isEqualTo("itemType is only allowed for GENERAL_ITEM items");
        assertThat(CatalogItemValidator.validate(withArmor)).isEqualTo("armor fields are only allowed for ARMOR items");
    }

    @Test
    void rangesMustBeConsistent() {
        CatalogItem negative = weaponItem();
        negative.getWeaponStats().setNormalRange(-5);
        CatalogItem longWithoutNormal = weaponItem();
        longWithoutNormal.getWeaponStats().setLongRange(60);
        CatalogItem longShorterThanNormal = weaponItem();
        longShorterThanNormal.getWeaponStats().setNormalRange(60);
        longShorterThanNormal.getWeaponStats().setLongRange(20);
        CatalogItem equal = weaponItem();
        equal.getWeaponStats().setNormalRange(20);
        equal.getWeaponStats().setLongRange(20);

        assertThat(CatalogItemValidator.validate(negative)).isEqualTo("normalRange must not be negative");
        assertThat(CatalogItemValidator.validate(longWithoutNormal)).isEqualTo("longRange requires normalRange");
        assertThat(CatalogItemValidator.validate(longShorterThanNormal)).isEqualTo("longRange must be at least normalRange");
        assertThat(CatalogItemValidator.validate(equal)).isNull();
    }

    @Test
    void versatileDamageNeedsDieAndAmount() {
        CatalogItem dieOnly = weaponItem();
        dieOnly.getWeaponStats().setVersatileAmount(null);
        CatalogItem negativeAmount = weaponItem();
        negativeAmount.getWeaponStats().setVersatileAmount(-1);

        assertThat(CatalogItemValidator.validate(dieOnly)).isEqualTo("versatileDie and versatileAmount must be set together");
        assertThat(CatalogItemValidator.validate(negativeAmount)).isEqualTo("versatileAmount must not be negative");
    }

    @Test
    void damagesAreLimitedAndComplete() {
        CatalogItem three = weaponItem();
        three.getWeaponStats().getDamages().add(new WeaponDamage(DamageDie.D6, 1, null, DamageTypes.FIRE));
        three.getWeaponStats().getDamages().add(new WeaponDamage(DamageDie.D6, 1, null, DamageTypes.COLD));
        CatalogItem missingType = weaponItem();
        missingType.getWeaponStats().getDamages().add(new WeaponDamage(DamageDie.D6, 1, null, null));
        CatalogItem missingAmount = weaponItem();
        missingAmount.getWeaponStats().getDamages().add(new WeaponDamage(DamageDie.D6, null, null, DamageTypes.FIRE));
        CatalogItem negativeAmount = weaponItem();
        negativeAmount.getWeaponStats().getDamages().add(new WeaponDamage(DamageDie.D6, -1, null, DamageTypes.FIRE));
        CatalogItem noDamage = weaponItem();
        noDamage.getWeaponStats().getDamages().clear();

        assertThat(CatalogItemValidator.validate(three)).isEqualTo("a weapon can have at most two damages");
        assertThat(CatalogItemValidator.validate(missingType)).isEqualTo("die, amount and damageType are required for every damage");
        assertThat(CatalogItemValidator.validate(missingAmount)).isEqualTo("die, amount and damageType are required for every damage");
        assertThat(CatalogItemValidator.validate(negativeAmount)).isEqualTo("damage amount must not be negative");
        assertThat(CatalogItemValidator.validate(noDamage)).isNull();
    }
}
