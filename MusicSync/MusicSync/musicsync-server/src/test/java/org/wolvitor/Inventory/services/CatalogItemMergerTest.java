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
import org.wolvitor.dtos.Inventory.WeaponDamageDTO;
import org.wolvitor.dtos.Inventory.WeaponStatsRequestDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ArmorClassification;
import org.wolvitor.enums.ArmorType;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;
import org.wolvitor.enums.WeaponMastery;
import org.wolvitor.enums.WeaponProperty;
import org.wolvitor.enums.WeaponType;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class CatalogItemMergerTest {

    private static BaseArmor hide() {
        return new BaseArmor(3L, ArmorType.HIDE, ArmorClassification.MEDIUM, 12, Ability.DEX, 2, 0, null, false,
                12.0, new BigDecimal("10.00"));
    }

    private static BaseArmor plate() {
        return new BaseArmor(12L, ArmorType.PLATE, ArmorClassification.HEAVY, 18, null, null, 0, 15, true,
                65.0, new BigDecimal("1500.00"));
    }

    private static BaseWeapon spear() {
        return new BaseWeapon(7L, WeaponType.SPEAR, false, false, DamageDie.D6, 1, null, DamageTypes.PIERCING,
                Set.of(WeaponProperty.THROWN, WeaponProperty.VERSATILE), 20, 60, DamageDie.D8, 1, 3.0,
                new BigDecimal("1.00"));
    }

    private static BaseWeapon longbow() {
        return new BaseWeapon(36L, WeaponType.LONGBOW, true, true, DamageDie.D8, 1, null, DamageTypes.PIERCING,
                Set.of(WeaponProperty.AMMUNITION, WeaponProperty.HEAVY, WeaponProperty.TWO_HANDED), 150, 600, null,
                null, 2.0, new BigDecimal("50.00"));
    }

    private static BaseWeapon net() {
        return new BaseWeapon(37L, WeaponType.NET, true, true, DamageDie.NONE, 0, null, null,
                Set.of(WeaponProperty.SPECIAL, WeaponProperty.THROWN), 5, 15, null, null, 3.0,
                new BigDecimal("1.00"));
    }

    @Test
    void armorStatsCopyEveryBaseValue() {
        ItemArmorStats stats = CatalogItemMerger.armorStatsFrom(plate());

        assertThat(stats.getBaseArmor().getId()).isEqualTo(12L);
        assertThat(stats.getBaseAc()).isEqualTo(18);
        assertThat(stats.getAbility()).isNull();
        assertThat(stats.getMaxAbilityBonus()).isNull();
        assertThat(stats.getFlatBonus()).isZero();
        assertThat(stats.getStrRequirement()).isEqualTo(15);
        assertThat(stats.isStealthDisadvantage()).isTrue();
    }

    @Test
    void weaponStatsCopyEveryBaseValueAndPickDefaults() {
        ItemWeaponStats melee = CatalogItemMerger.weaponStatsFrom(spear());
        assertThat(melee.getBaseWeapon().getId()).isEqualTo(7L);
        assertThat(melee.getAttackAbility()).isEqualTo(Ability.STR);
        assertThat(melee.getAttackModifier()).isZero();
        assertThat(melee.getProperties()).containsExactlyInAnyOrder(WeaponProperty.THROWN, WeaponProperty.VERSATILE);
        assertThat(melee.getNormalRange()).isEqualTo(20);
        assertThat(melee.getLongRange()).isEqualTo(60);
        assertThat(melee.getVersatileDie()).isEqualTo(DamageDie.D8);
        assertThat(melee.getVersatileAmount()).isEqualTo(1);
        assertThat(melee.getDamages()).singleElement().satisfies(d -> {
            assertThat(d.getDie()).isEqualTo(DamageDie.D6);
            assertThat(d.getAmount()).isEqualTo(1);
            assertThat(d.getBaseDamage()).isNull();
            assertThat(d.getDamageType()).isEqualTo(DamageTypes.PIERCING);
        });

        assertThat(CatalogItemMerger.weaponStatsFrom(longbow()).getAttackAbility()).isEqualTo(Ability.DEX);
        assertThat(CatalogItemMerger.weaponStatsFrom(net()).getDamages()).isEmpty();
    }

    @Test
    void newWeaponStatsCopyTheBasesMastery() {
        BaseWeapon spearWithMastery = new BaseWeapon(7L, WeaponType.SPEAR, false, false, DamageDie.D6, 1, null,
                DamageTypes.PIERCING, Set.of(WeaponProperty.THROWN, WeaponProperty.VERSATILE), 20, 60, DamageDie.D8,
                1, 3.0, new BigDecimal("1.00"), WeaponMastery.SAP);

        ItemWeaponStats stats = CatalogItemMerger.weaponStatsFrom(spearWithMastery);

        assertThat(stats.getMastery()).isEqualTo(WeaponMastery.SAP);
    }

    @Test
    void newWeaponStatsCopyANullMastery() {
        BaseWeapon netWithoutMastery = new BaseWeapon(37L, WeaponType.NET, true, true, DamageDie.NONE, 0, null, null,
                Set.of(WeaponProperty.SPECIAL, WeaponProperty.THROWN), 5, 15, null, null, 3.0,
                new BigDecimal("1.00"), null);

        ItemWeaponStats stats = CatalogItemMerger.weaponStatsFrom(netWithoutMastery);

        assertThat(stats.getMastery()).isNull();
    }

    @Test
    void copiedCollectionsAreIndependentOfTheBase() {
        BaseWeapon base = spear();
        ItemWeaponStats stats = CatalogItemMerger.weaponStatsFrom(base);

        stats.getProperties().add(WeaponProperty.FINESSE);

        assertThat(base.getProperties()).doesNotContain(WeaponProperty.FINESSE);
    }

    @Test
    void sentArmorValuesWinAndAbsentOnesStay() {
        ItemArmorStats stats = CatalogItemMerger.armorStatsFrom(hide());
        ArmorStatsRequestDTO request = new ArmorStatsRequestDTO();
        request.setBaseAC(13);
        request.setFlatBonus(1);
        request.setStrRequirement(Optional.of(10));

        CatalogItemMerger.applyArmor(stats, request);

        assertThat(stats.getBaseAc()).isEqualTo(13);
        assertThat(stats.getFlatBonus()).isEqualTo(1);
        assertThat(stats.getStrRequirement()).isEqualTo(10);
        assertThat(stats.getAbility()).isEqualTo(Ability.DEX);
        assertThat(stats.getMaxAbilityBonus()).isEqualTo(2);
        assertThat(stats.isStealthDisadvantage()).isFalse();
    }

    @Test
    void explicitNullClearsANullableArmorValue() {
        ItemArmorStats stats = CatalogItemMerger.armorStatsFrom(hide());
        ArmorStatsRequestDTO request = new ArmorStatsRequestDTO();
        request.setMaxAbilityBonus(Optional.empty());

        CatalogItemMerger.applyArmor(stats, request);

        assertThat(stats.getMaxAbilityBonus()).isNull();
        assertThat(stats.getAbility()).isEqualTo(Ability.DEX);
    }

    @Test
    void clearingTheAbilityAlsoClearsTheMaxBonus() {
        ItemArmorStats stats = CatalogItemMerger.armorStatsFrom(hide());
        ArmorStatsRequestDTO request = new ArmorStatsRequestDTO();
        request.setAbility(Optional.empty());

        CatalogItemMerger.applyArmor(stats, request);

        assertThat(stats.getAbility()).isNull();
        assertThat(stats.getMaxAbilityBonus()).isNull();
    }

    @Test
    void applyingNoArmorRequestChangesNothing() {
        ItemArmorStats stats = CatalogItemMerger.armorStatsFrom(hide());

        CatalogItemMerger.applyArmor(stats, null);

        assertThat(stats.getBaseAc()).isEqualTo(12);
        assertThat(stats.getMaxAbilityBonus()).isEqualTo(2);
    }

    @Test
    void sentWeaponValuesWinListsAreReplacedAndNullsClear() {
        ItemWeaponStats stats = CatalogItemMerger.weaponStatsFrom(spear());
        WeaponStatsRequestDTO request = new WeaponStatsRequestDTO();
        request.setAttackAbility(Ability.DEX);
        request.setAttackModifier(1);
        request.setProperties(List.of(WeaponProperty.FINESSE));
        request.setNormalRange(Optional.empty());
        request.setLongRange(Optional.empty());
        request.setVersatileDie(Optional.empty());
        request.setVersatileAmount(Optional.empty());
        request.setDamages(List.of(
                new WeaponDamageDTO(DamageDie.D6, 1, null, DamageTypes.PIERCING),
                new WeaponDamageDTO(DamageDie.D4, 1, 2, DamageTypes.POISON)));

        CatalogItemMerger.applyWeapon(stats, request);

        assertThat(stats.getAttackAbility()).isEqualTo(Ability.DEX);
        assertThat(stats.getAttackModifier()).isEqualTo(1);
        assertThat(stats.getProperties()).containsExactly(WeaponProperty.FINESSE);
        assertThat(stats.getNormalRange()).isNull();
        assertThat(stats.getLongRange()).isNull();
        assertThat(stats.getVersatileDie()).isNull();
        assertThat(stats.getVersatileAmount()).isNull();
        assertThat(stats.getDamages()).extracting(WeaponDamage::getDamageType)
                .containsExactly(DamageTypes.PIERCING, DamageTypes.POISON);
        assertThat(stats.getDamages().get(1).getBaseDamage()).isEqualTo(2);
    }

    @Test
    void absentWeaponValuesStay() {
        ItemWeaponStats stats = CatalogItemMerger.weaponStatsFrom(spear());

        CatalogItemMerger.applyWeapon(stats, new WeaponStatsRequestDTO());

        assertThat(stats.getAttackAbility()).isEqualTo(Ability.STR);
        assertThat(stats.getProperties()).containsExactlyInAnyOrder(WeaponProperty.THROWN, WeaponProperty.VERSATILE);
        assertThat(stats.getNormalRange()).isEqualTo(20);
        assertThat(stats.getDamages()).hasSize(1);
    }

    @Test
    void anAbsentMasteryKeepsTheCurrentOne() {
        ItemWeaponStats stats = new ItemWeaponStats();
        stats.setMastery(WeaponMastery.SAP);
        WeaponStatsRequestDTO request = new WeaponStatsRequestDTO();

        CatalogItemMerger.applyWeapon(stats, request);

        assertThat(stats.getMastery()).isEqualTo(WeaponMastery.SAP);
    }

    @Test
    void anEmptyOptionalClearsTheMastery() {
        ItemWeaponStats stats = new ItemWeaponStats();
        stats.setMastery(WeaponMastery.SAP);
        WeaponStatsRequestDTO request = new WeaponStatsRequestDTO();
        request.setMastery(Optional.empty());

        CatalogItemMerger.applyWeapon(stats, request);

        assertThat(stats.getMastery()).isNull();
    }

    @Test
    void aValueOverridesTheMastery() {
        ItemWeaponStats stats = new ItemWeaponStats();
        stats.setMastery(WeaponMastery.SAP);
        WeaponStatsRequestDTO request = new WeaponStatsRequestDTO();
        request.setMastery(Optional.of(WeaponMastery.VEX));

        CatalogItemMerger.applyWeapon(stats, request);

        assertThat(stats.getMastery()).isEqualTo(WeaponMastery.VEX);
    }

    @Test
    void laterBaseChangesDontTouchCopiedStats() {
        BaseArmor base = hide();
        ItemArmorStats stats = CatalogItemMerger.armorStatsFrom(base);
        BaseArmor changedBase = new BaseArmor(3L, ArmorType.HIDE, ArmorClassification.MEDIUM, 99, Ability.DEX, 9, 0,
                null, false, 12.0, new BigDecimal("10.00"));

        stats.setBaseArmor(changedBase);

        assertThat(stats.getBaseAc()).isEqualTo(12);
        assertThat(stats.getMaxAbilityBonus()).isEqualTo(2);
    }

    @Test
    void topLevelSentValuesWinAbsentOnesStayAndNullsClear() {
        CatalogItem item = new CatalogItem(1L, "Old", "Old text", ItemType.GEAR, Rarity.COMMON, 2.0);
        item.setValue(new BigDecimal("5.00"));
        CatalogItemRequestDTO request = new CatalogItemRequestDTO();
        request.setName("New");
        request.setDescription(Optional.empty());
        request.setRarity(Rarity.RARE);
        request.setValue(Optional.of(new BigDecimal("7.25")));
        request.setAttunable(true);

        CatalogItemMerger.applyTopLevel(item, request);

        assertThat(item.getName()).isEqualTo("New");
        assertThat(item.getDescription()).isNull();
        assertThat(item.getItemType()).isEqualTo(ItemType.GEAR);
        assertThat(item.getRarity()).isEqualTo(Rarity.RARE);
        assertThat(item.getValue()).isEqualByComparingTo("7.25");
        assertThat(item.getWeight()).isEqualTo(2.0);
        assertThat(item.isAttunable()).isTrue();
    }

    @Test
    void topLevelNeverTouchesCategoryOrCampaign() {
        CatalogItem item = new CatalogItem(1L, "Old", null, ItemType.GEAR, Rarity.COMMON, null);
        item.setCampaignId(4L);
        CatalogItemRequestDTO request = new CatalogItemRequestDTO();
        request.setCategory(org.wolvitor.enums.ItemCategory.WEAPON);

        CatalogItemMerger.applyTopLevel(item, request);

        assertThat(item.getCategory()).isEqualTo(org.wolvitor.enums.ItemCategory.GENERAL_ITEM);
        assertThat(item.getCampaignId()).isEqualTo(4L);
    }
}
