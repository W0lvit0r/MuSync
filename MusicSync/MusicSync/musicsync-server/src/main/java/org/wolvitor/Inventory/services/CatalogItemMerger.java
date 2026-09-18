package org.wolvitor.Inventory.services;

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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

// Applies a CatalogItemRequestDTO onto starting values (MUSYNC-211): the base
// armor/weapon's values on create, the item's current values on update. An
// absent field keeps the starting value, an Optional field sent as JSON null
// clears it, a present list replaces the whole list. Category and campaign
// are never touched here -- CatalogService owns those. Pure: no repository
// access, so every rule is unit-testable.
public final class CatalogItemMerger {

    private CatalogItemMerger() {
    }

    public static ItemArmorStats armorStatsFrom(BaseArmor base) {
        ItemArmorStats stats = new ItemArmorStats();
        stats.setBaseArmor(base);
        stats.setBaseAc(base.getBaseAc());
        stats.setAbility(base.getAbility());
        stats.setMaxAbilityBonus(base.getMaxAbilityBonus());
        stats.setFlatBonus(base.getFlatBonus());
        stats.setStrRequirement(base.getStrRequirement());
        stats.setStealthDisadvantage(base.isStealthDisadvantage());
        return stats;
    }

    // Ranged weapons attack with DEX, everything else with STR (a FINESSE
    // weapon's DM can pick DEX in the request).
    public static ItemWeaponStats weaponStatsFrom(BaseWeapon base) {
        ItemWeaponStats stats = new ItemWeaponStats();
        stats.setBaseWeapon(base);
        stats.setAttackAbility(base.isRanged() ? Ability.DEX : Ability.STR);
        stats.setAttackModifier(0);
        stats.setProperties(new HashSet<>(base.getProperties()));
        stats.setNormalRange(base.getNormalRange());
        stats.setLongRange(base.getLongRange());
        stats.setVersatileDie(base.getVersatileDie());
        stats.setVersatileAmount(base.getVersatileAmount());
        stats.setMastery(base.getMastery());
        List<WeaponDamage> damages = new ArrayList<>();
        if (base.getDamageType() != null) {
            damages.add(new WeaponDamage(base.getDamageDie(), base.getDamageAmount(), base.getDamageFlat(),
                    base.getDamageType()));
        }
        stats.setDamages(damages);
        return stats;
    }

    public static void applyTopLevel(CatalogItem item, CatalogItemRequestDTO request) {
        item.setName(sentOr(request.getName(), item.getName()));
        item.setDescription(sentOrCleared(request.getDescription(), item.getDescription()));
        item.setItemType(sentOr(request.getItemType(), item.getItemType()));
        item.setRarity(sentOr(request.getRarity(), item.getRarity()));
        item.setValue(sentOrCleared(request.getValue(), item.getValue()));
        item.setWeight(sentOrCleared(request.getWeight(), item.getWeight()));
        item.setAttunable(sentOr(request.getAttunable(), item.isAttunable()));
    }

    // baseArmorId is not handled here: CatalogService resolves and swaps it.
    public static void applyArmor(ItemArmorStats stats, ArmorStatsRequestDTO request) {
        if (request != null) {
            stats.setBaseAc(sentOr(request.getBaseAC(), stats.getBaseAc()));
            stats.setAbility(sentOrCleared(request.getAbility(), stats.getAbility()));
            stats.setMaxAbilityBonus(sentOrCleared(request.getMaxAbilityBonus(), stats.getMaxAbilityBonus()));
            stats.setFlatBonus(sentOr(request.getFlatBonus(), stats.getFlatBonus()));
            stats.setStrRequirement(sentOrCleared(request.getStrRequirement(), stats.getStrRequirement()));
            stats.setStealthDisadvantage(sentOr(request.getStealthDisadvantage(), stats.isStealthDisadvantage()));
        }
        // A cap on an ability bonus means nothing without an ability.
        if (stats.getAbility() == null) {
            stats.setMaxAbilityBonus(null);
        }
    }

    // baseWeaponId is not handled here: CatalogService resolves and swaps it.
    public static void applyWeapon(ItemWeaponStats stats, WeaponStatsRequestDTO request) {
        if (request == null) {
            return;
        }
        stats.setAttackAbility(sentOr(request.getAttackAbility(), stats.getAttackAbility()));
        stats.setAttackModifier(sentOr(request.getAttackModifier(), stats.getAttackModifier()));
        if (request.getProperties() != null) {
            stats.getProperties().clear();
            stats.getProperties().addAll(request.getProperties());
        }
        stats.setNormalRange(sentOrCleared(request.getNormalRange(), stats.getNormalRange()));
        stats.setLongRange(sentOrCleared(request.getLongRange(), stats.getLongRange()));
        stats.setVersatileDie(sentOrCleared(request.getVersatileDie(), stats.getVersatileDie()));
        stats.setVersatileAmount(sentOrCleared(request.getVersatileAmount(), stats.getVersatileAmount()));
        stats.setMastery(sentOrCleared(request.getMastery(), stats.getMastery()));
        if (request.getDamages() != null) {
            stats.getDamages().clear();
            request.getDamages().forEach(d -> stats.getDamages().add(
                    new WeaponDamage(d.getDie(), d.getAmount(), d.getBaseDamage(), d.getDamageType())));
        }
    }

    private static <T> T sentOr(T sent, T current) {
        return sent != null ? sent : current;
    }

    // sent == null: the field was absent. Optional.empty(): it was sent as null.
    private static <T> T sentOrCleared(Optional<T> sent, T current) {
        return sent != null ? sent.orElse(null) : current;
    }
}
