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

    private static BaseWeapon longsword() {
        return new BaseWeapon(22L, WeaponType.LONGSWORD, true, false, DamageDie.D8, 1, null, DamageTypes.SLASHING,
                Set.of(WeaponProperty.VERSATILE), null, null, DamageDie.D10, 1, 3.0, new BigDecimal("15.00"));
    }

    private static BaseWeapon dagger() {
        return new BaseWeapon(2L, WeaponType.DAGGER, false, false, DamageDie.D4, 1, null, DamageTypes.PIERCING,
                Set.of(WeaponProperty.FINESSE, WeaponProperty.LIGHT, WeaponProperty.THROWN), 20, 60, null, null, 1.0,
                new BigDecimal("2.00"));
    }

    private static BaseWeapon handaxe() {
        return new BaseWeapon(4L, WeaponType.HANDAXE, false, false, DamageDie.D6, 1, null, DamageTypes.SLASHING,
                Set.of(WeaponProperty.LIGHT, WeaponProperty.THROWN), 20, 60, null, null, 2.0, new BigDecimal("5.00"));
    }

    private static BaseWeapon glaive() {
        return new BaseWeapon(17L, WeaponType.GLAIVE, true, false, DamageDie.D10, 1, null, DamageTypes.SLASHING,
                Set.of(WeaponProperty.HEAVY, WeaponProperty.REACH, WeaponProperty.TWO_HANDED), null, null, null, null,
                6.0, new BigDecimal("20.00"));
    }

    private static BaseWeapon longbow() {
        return new BaseWeapon(36L, WeaponType.LONGBOW, true, true, DamageDie.D8, 1, null, DamageTypes.PIERCING,
                Set.of(WeaponProperty.AMMUNITION, WeaponProperty.HEAVY, WeaponProperty.TWO_HANDED), 150, 600, null,
                null, 2.0, new BigDecimal("50.00"));
    }

    private static BaseWeapon net() {
        return new BaseWeapon(37L, WeaponType.NET, true, true, DamageDie.NONE, 0, null, null,
                Set.of(WeaponProperty.SPECIAL, WeaponProperty.THROWN), 5, 15, null, null, 3.0, new BigDecimal("1.00"));
    }

    // A weapon on the Longsword base, with exactly the given properties.
    private static CatalogItem weapon(String name, WeaponProperty... properties) {
        CatalogItem item = weapon(name, longsword());
        item.getWeaponStats().getProperties().clear();
        item.getWeaponStats().getProperties().addAll(Set.of(properties));
        return item;
    }

    // A weapon with the base's values, as created through the catalog.
    private static CatalogItem weapon(String name, BaseWeapon base) {
        CatalogItem item = new CatalogItem();
        item.setId(10L);
        item.setName(name);
        item.setCategory(ItemCategory.WEAPON);
        item.setRarity(Rarity.RARE);
        ItemWeaponStats stats = CatalogItemMerger.weaponStatsFrom(base);
        stats.setAttackModifier(1);
        item.setWeaponStats(stats);
        return item;
    }

    private static int rangeOf(CatalogItem item) {
        return WeaponAttackActionSync.rangeOf(item.getWeaponStats());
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
    void meleeWeaponsAttackInMeleeRangeWith10FeetForReach() {
        assertThat(rangeOf(weapon("Longsword", longsword()))).isEqualTo(5);
        assertThat(rangeOf(weapon("Club"))).isEqualTo(5);
        assertThat(rangeOf(weapon("Glaive", glaive()))).isEqualTo(10);
        assertThat(rangeOf(weapon("Odd Polearm", WeaponProperty.REACH))).isEqualTo(10);
    }

    // Throwing is a separate attack mode (like versatile) that doesn't get its
    // own Action yet; the generated attack is the melee one.
    @Test
    void thrownMeleeWeaponsAttackInMeleeRangeDespiteTheirNormalRange() {
        CatalogItem dagger = weapon("Dagger", dagger());
        CatalogItem handaxe = weapon("Handaxe", handaxe());
        CatalogItem thrownWithReach = weapon("Odd Spear", WeaponProperty.REACH, WeaponProperty.THROWN);
        thrownWithReach.getWeaponStats().setNormalRange(20);
        thrownWithReach.getWeaponStats().setLongRange(60);

        assertThat(dagger.getWeaponStats().getNormalRange()).isEqualTo(20);
        assertThat(rangeOf(dagger)).isEqualTo(5);
        assertThat(rangeOf(handaxe)).isEqualTo(5);
        assertThat(rangeOf(thrownWithReach)).isEqualTo(10);
    }

    @Test
    void rangedWeaponsUseTheirNormalRange() {
        CatalogItem longbow = weapon("Longbow", longbow());
        CatalogItem shortenedBow = weapon("Short-Sighted Bow", longbow());
        shortenedBow.getWeaponStats().setNormalRange(40);
        shortenedBow.getWeaponStats().setLongRange(80);
        CatalogItem bowWithoutRange = weapon("Rangeless Bow", longbow());
        bowWithoutRange.getWeaponStats().setNormalRange(null);
        bowWithoutRange.getWeaponStats().setLongRange(null);

        assertThat(rangeOf(longbow)).isEqualTo(150);
        assertThat(rangeOf(shortenedBow)).isEqualTo(40);
        assertThat(rangeOf(weapon("Net", net()))).isEqualTo(5);
        assertThat(rangeOf(bowWithoutRange)).isEqualTo(5);
    }

    @Test
    void statsWithoutABaseWeaponCountAsMelee() {
        CatalogItem dagger = weapon("Dagger", dagger());
        dagger.getWeaponStats().setBaseWeapon(null);

        assertThat(rangeOf(dagger)).isEqualTo(5);
    }

    @Test
    void theGeneratedAttackOfAThrownMeleeWeaponHasMeleeRange() {
        CatalogItem dagger = weapon("Dagger", dagger());

        sync.sync(dagger);

        assertThat(weaponAttack(dagger).getRange()).isEqualTo(5);
        assertThat(weaponAttack(dagger).getMainAbility()).isEqualTo(Ability.STR);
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
        CatalogItem net = weapon("Net", net());
        assertThat(net.getWeaponStats().getDamages()).isEmpty();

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

    @Test
    void theGeneratedAttackTakesItsNameFromTheItem() {
        CatalogItem item = weapon("Ember Longsword");

        sync.sync(item);

        assertThat(weaponAttack(item).getName()).isEqualTo("Ember Longsword");
    }

    @Test
    void renamingTheItemRenamesTheAttack() {
        CatalogItem item = weapon("Ember Longsword");
        sync.sync(item);

        item.setName("Frost Longsword");
        sync.sync(item);

        assertThat(weaponAttack(item).getName()).isEqualTo("Frost Longsword");
    }

    // The weapon attack path is exempt from the request-path name-length
    // validation by design and must never throw; an item name beyond the
    // Action's 120-char column is truncated instead of rejected.
    @Test
    void anOverLongItemNameIsTruncatedRatherThanRejected() {
        String longName = "x".repeat(255);
        CatalogItem item = weapon(longName);

        sync.sync(item);

        assertThat(weaponAttack(item).getName()).isEqualTo("x".repeat(120));
    }

    @Test
    void reSyncingAfterAnOverLongRenameTruncatesAgain() {
        CatalogItem item = weapon("Ember Longsword");
        sync.sync(item);

        item.setName("y".repeat(200));
        sync.sync(item);

        assertThat(weaponAttack(item).getName()).isEqualTo("y".repeat(120));
    }
}
