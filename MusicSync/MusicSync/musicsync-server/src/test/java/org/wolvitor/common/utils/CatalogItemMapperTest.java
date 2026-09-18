package org.wolvitor.common.utils;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Inventory.entities.BaseArmor;
import org.wolvitor.Inventory.entities.BaseWeapon;
import org.wolvitor.Inventory.entities.ItemArmorStats;
import org.wolvitor.Inventory.entities.ItemWeaponStats;
import org.wolvitor.Inventory.entities.WeaponDamage;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.dtos.common.CatalogItemDTO;
import org.wolvitor.dtos.Inventory.WeaponStatsDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.ArmorClassification;
import org.wolvitor.enums.ArmorType;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.ItemCategory;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;
import org.wolvitor.enums.WeaponMastery;
import org.wolvitor.enums.WeaponProperty;
import org.wolvitor.enums.WeaponType;

import java.math.BigDecimal;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class CatalogItemMapperTest {

    @Test
    void mapsAGeneralItemWithoutStats() {
        CatalogItem potion = new CatalogItem(4L, "Potion", "Heals.", ItemType.MAGIC_ITEMS, Rarity.COMMON, 0.5);
        potion.setValue(new BigDecimal("50.00"));
        potion.setAttunable(true);

        CatalogItemDTO dto = CatalogItemMapper.toDto(potion);

        assertThat(dto.getCategory()).isEqualTo(ItemCategory.GENERAL_ITEM);
        assertThat(dto.getItemType()).isEqualTo(ItemType.MAGIC_ITEMS);
        assertThat(dto.getValue()).isEqualByComparingTo("50.00");
        assertThat(dto.isAttunable()).isTrue();
        assertThat(dto.getArmor()).isNull();
        assertThat(dto.getWeapon()).isNull();
    }

    @Test
    void mapsArmorStatsWithTheirBase() {
        CatalogItem item = new CatalogItem();
        item.setId(5L);
        item.setCategory(ItemCategory.ARMOR);
        ItemArmorStats stats = new ItemArmorStats();
        stats.setBaseArmor(new BaseArmor(3L, ArmorType.HIDE, ArmorClassification.MEDIUM, 12, Ability.DEX, 2, 0,
                null, false, 12.0, new BigDecimal("10.00")));
        stats.setBaseAc(13);
        stats.setAbility(Ability.DEX);
        stats.setMaxAbilityBonus(3);
        stats.setFlatBonus(1);
        stats.setStealthDisadvantage(true);
        item.setArmorStats(stats);

        CatalogItemDTO dto = CatalogItemMapper.toDto(item);

        assertThat(dto.getArmor().getBaseArmorId()).isEqualTo(3L);
        assertThat(dto.getArmor().getArmorType()).isEqualTo(ArmorType.HIDE);
        assertThat(dto.getArmor().getClassification()).isEqualTo(ArmorClassification.MEDIUM);
        assertThat(dto.getArmor().getBaseAC()).isEqualTo(13);
        assertThat(dto.getArmor().getAbility()).isEqualTo(Ability.DEX);
        assertThat(dto.getArmor().getMaxAbilityBonus()).isEqualTo(3);
        assertThat(dto.getArmor().getFlatBonus()).isEqualTo(1);
        assertThat(dto.getArmor().getStrRequirement()).isNull();
        assertThat(dto.getArmor().isStealthDisadvantage()).isTrue();
        assertThat(dto.getWeapon()).isNull();
    }

    private static ItemWeaponStats longswordStats() {
        ItemWeaponStats stats = new ItemWeaponStats();
        stats.setBaseWeapon(new BaseWeapon(22L, WeaponType.LONGSWORD, true, false, DamageDie.D8, 1, null,
                DamageTypes.SLASHING, Set.of(WeaponProperty.VERSATILE), null, null, DamageDie.D10, 1, 3.0,
                new BigDecimal("15.00")));
        stats.setAttackAbility(Ability.STR);
        stats.setAttackModifier(2);
        stats.getProperties().add(WeaponProperty.VERSATILE);
        stats.getProperties().add(WeaponProperty.FINESSE);
        stats.setVersatileDie(DamageDie.D10);
        stats.setVersatileAmount(1);
        stats.getDamages().add(new WeaponDamage(DamageDie.D8, 1, null, DamageTypes.SLASHING));
        stats.getDamages().add(new WeaponDamage(DamageDie.D6, 2, 1, DamageTypes.FIRE));
        return stats;
    }

    @Test
    void mapsWeaponStatsWithSortedPropertiesAndOrderedDamages() {
        CatalogItem item = new CatalogItem();
        item.setId(6L);
        item.setCategory(ItemCategory.WEAPON);
        item.setWeaponStats(longswordStats());

        CatalogItemDTO dto = CatalogItemMapper.toDto(item);

        assertThat(dto.getWeapon().getBaseWeaponId()).isEqualTo(22L);
        assertThat(dto.getWeapon().getWeaponType()).isEqualTo(WeaponType.LONGSWORD);
        assertThat(dto.getWeapon().isMartial()).isTrue();
        assertThat(dto.getWeapon().isRanged()).isFalse();
        assertThat(dto.getWeapon().getAttackAbility()).isEqualTo(Ability.STR);
        assertThat(dto.getWeapon().getAttackModifier()).isEqualTo(2);
        assertThat(dto.getWeapon().getProperties()).containsExactly(WeaponProperty.FINESSE, WeaponProperty.VERSATILE);
        assertThat(dto.getWeapon().getVersatileDie()).isEqualTo(DamageDie.D10);
        assertThat(dto.getWeapon().getVersatileAmount()).isEqualTo(1);
        assertThat(dto.getWeapon().getDamages()).hasSize(2);
        assertThat(dto.getWeapon().getDamages().get(1).getDie()).isEqualTo(DamageDie.D6);
        assertThat(dto.getWeapon().getDamages().get(1).getAmount()).isEqualTo(2);
        assertThat(dto.getWeapon().getDamages().get(1).getBaseDamage()).isEqualTo(1);
        assertThat(dto.getWeapon().getDamages().get(1).getDamageType()).isEqualTo(DamageTypes.FIRE);
    }

    @Test
    void theWeaponsMasteryReachesTheDto() {
        ItemWeaponStats stats = longswordStats();
        stats.setMastery(WeaponMastery.SAP);

        WeaponStatsDTO dto = CatalogItemMapper.toDto(stats);

        assertThat(dto.getMastery()).isEqualTo(WeaponMastery.SAP);
    }

    @Test
    void aWeaponWithoutAMasteryMapsToNull() {
        WeaponStatsDTO dto = CatalogItemMapper.toDto(longswordStats());

        assertThat(dto.getMastery()).isNull();
    }

    @Test
    void attunableIsWrittenAsIsAttunable() throws Exception {
        CatalogItemDTO dto = new CatalogItemDTO(1L, "Ring", null, ItemType.MAGIC_ITEMS, Rarity.RARE, null);
        dto.setAttunable(true);

        ObjectMapper objectMapper = new ObjectMapper();
        JsonNode json = objectMapper.readTree(objectMapper.writeValueAsString(dto));

        assertThat(json.get("isAttunable").asBoolean()).isTrue();
        assertThat(json.has("attunable")).isFalse();
    }

    @Test
    void mapsTheItemsActionsAndPassives() {
        CatalogItem ring = new CatalogItem(7L, "Ring of Embers", null, ItemType.MAGIC_ITEMS, Rarity.RARE, 0.1);
        Action flare = new Action(70L, null, ActionType.ACTION, false, "Flare", null, null, null, null, null,
                new java.util.ArrayList<>());
        flare.setRequiresAttunement(true);
        ring.getActions().add(flare);
        Passive warmth = new Passive(71L, null, "Warmth", "Cozy.", new java.util.ArrayList<>(),
                new java.util.ArrayList<>(), new java.util.ArrayList<>());
        ring.getPassives().add(warmth);

        CatalogItemDTO dto = CatalogItemMapper.toDto(ring);

        assertThat(dto.getActions()).singleElement().satisfies(action -> {
            assertThat(action.getId()).isEqualTo(70L);
            assertThat(action.isRequiresAttunement()).isTrue();
        });
        assertThat(dto.getPassives()).singleElement().satisfies(passive -> {
            assertThat(passive.getName()).isEqualTo("Warmth");
            assertThat(passive.isRequiresAttunement()).isFalse();
        });
        assertThat(CatalogItemMapper.toDto(new CatalogItem(8L, "Torch", null, ItemType.GEAR, Rarity.COMMON, 1.0))
                .getActions()).isEmpty();
    }
}
