package org.wolvitor.Inventory.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Inventory.entities.BaseWeapon;
import org.wolvitor.Inventory.entities.ItemWeaponStats;
import org.wolvitor.Inventory.entities.WeaponDamage;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.ItemCategory;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;
import org.wolvitor.enums.WeaponProperty;
import org.wolvitor.enums.WeaponType;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class WeaponAttackActionSyncTest {

    private final WeaponAttackActionSync sync = new WeaponAttackActionSync();

    private static CatalogItem weapon(String name, WeaponProperty... properties) {
        CatalogItem item = new CatalogItem();
        item.setId(10L);
        item.setName(name);
        item.setCategory(ItemCategory.WEAPON);
        item.setRarity(Rarity.RARE);
        ItemWeaponStats stats = CatalogItemMerger.weaponStatsFrom(new BaseWeapon(22L, WeaponType.LONGSWORD, true, false,
                DamageDie.D8, 1, null, DamageTypes.SLASHING, Set.of(WeaponProperty.VERSATILE), null, null,
                DamageDie.D10, 1, 3.0, new BigDecimal("15.00")));
        stats.getProperties().clear();
        stats.getProperties().addAll(Set.of(properties));
        stats.setAttackModifier(1);
        item.setWeaponStats(stats);
        return item;
    }

    private static Action weaponAttack(CatalogItem item) {
        assertThat(item.getActions()).filteredOn(Action::isWeaponAttack).hasSize(1);
        return item.getActions().stream().filter(Action::isWeaponAttack).findFirst().orElseThrow();
    }

    @Test
    void createsTheAttackFromTheWeaponValues() {
        CatalogItem item = weapon("Flame Tongue", WeaponProperty.VERSATILE);
        item.getWeaponStats().getDamages().add(new WeaponDamage(DamageDie.D6, 2, null, DamageTypes.FIRE));

        sync.sync(item);

        Action attack = weaponAttack(item);
        assertThat(attack.getCatalogItem()).isSameAs(item);
        assertThat(attack.getFeature()).isNull();
        assertThat(attack.getDescription()).isEqualTo("Flame Tongue");
        assertThat(attack.getActionType()).isEqualTo(ActionType.ACTION);
        assertThat(attack.isAttack()).isTrue();
        assertThat(attack.getMainAbility()).isEqualTo(Ability.STR);
        assertThat(attack.getAttackModifier()).isEqualTo(1);
        assertThat(attack.getRange()).isEqualTo(5);
        assertThat(attack.getDurationAmount()).isNull();
        assertThat(attack.getDurationUnit()).isNull();
        assertThat(attack.isRequiresAttunement()).isFalse();
        assertThat(attack.getDamages()).extracting(Damage::getDamageType)
                .containsExactly(DamageTypes.SLASHING, DamageTypes.FIRE);
        assertThat(attack.getDamages()).allSatisfy(damage -> assertThat(damage.getAction()).isSameAs(attack));
    }

    @Test
    void rangeRules() {
        CatalogItem reach = weapon("Glaive", WeaponProperty.REACH);
        CatalogItem ranged = weapon("Longbow", WeaponProperty.AMMUNITION);
        ranged.getWeaponStats().setNormalRange(150);
        CatalogItem thrownWithReach = weapon("Odd Spear", WeaponProperty.REACH, WeaponProperty.THROWN);
        thrownWithReach.getWeaponStats().setNormalRange(20);

        assertThat(WeaponAttackActionSync.rangeOf(weapon("Club").getWeaponStats())).isEqualTo(5);
        assertThat(WeaponAttackActionSync.rangeOf(reach.getWeaponStats())).isEqualTo(10);
        assertThat(WeaponAttackActionSync.rangeOf(ranged.getWeaponStats())).isEqualTo(150);
        assertThat(WeaponAttackActionSync.rangeOf(thrownWithReach.getWeaponStats())).isEqualTo(20);
    }

    @Test
    void updatesTheExistingAttackInsteadOfAddingOne() {
        CatalogItem item = weapon("Flame Tongue");
        sync.sync(item);
        Action first = weaponAttack(item);
        item.setName("Frost Brand");
        item.getWeaponStats().setAttackAbility(Ability.DEX);
        item.getWeaponStats().getDamages().clear();
        item.getWeaponStats().getDamages().add(new WeaponDamage(DamageDie.D6, 1, null, DamageTypes.COLD));

        sync.sync(item);

        assertThat(weaponAttack(item)).isSameAs(first);
        assertThat(first.getDescription()).isEqualTo("Frost Brand");
        assertThat(first.getMainAbility()).isEqualTo(Ability.DEX);
        assertThat(first.getDamages()).extracting(Damage::getDamageType).containsExactly(DamageTypes.COLD);
    }

    @Test
    void otherItemActionsAreLeftAlone() {
        CatalogItem item = weapon("Flame Tongue");
        Action ignite = new Action(50L, null, ActionType.BONUS_ACTION, false, "Ignite", null, null, null, null, null,
                new ArrayList<>());
        ignite.setCatalogItem(item);
        item.getActions().add(ignite);

        sync.sync(item);

        assertThat(item.getActions()).hasSize(2).contains(ignite);
        assertThat(ignite.getDescription()).isEqualTo("Ignite");
    }

    @Test
    void aWeaponWithoutDamageGetsAnAttackWithoutDamages() {
        CatalogItem net = weapon("Net", WeaponProperty.SPECIAL, WeaponProperty.THROWN);
        net.getWeaponStats().getDamages().clear();
        net.getWeaponStats().setNormalRange(5);

        sync.sync(net);

        assertThat(weaponAttack(net).getDamages()).isEmpty();
        assertThat(weaponAttack(net).getRange()).isEqualTo(5);
    }

    @Test
    void nonWeaponsAreIgnored() {
        CatalogItem torch = new CatalogItem(11L, "Torch", null, ItemType.GEAR, Rarity.COMMON, 1.0);

        sync.sync(torch);

        assertThat(torch.getActions()).isEmpty();
    }
}
