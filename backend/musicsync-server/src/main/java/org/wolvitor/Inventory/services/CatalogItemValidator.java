package org.wolvitor.Inventory.services;

import org.wolvitor.Inventory.entities.ItemArmorStats;
import org.wolvitor.Inventory.entities.ItemWeaponStats;
import org.wolvitor.Inventory.entities.WeaponDamage;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.dtos.Inventory.CatalogItemRequestDTO;
import org.wolvitor.enums.ArmorType;
import org.wolvitor.enums.ItemCategory;

import java.math.BigDecimal;

// Catalog item rules (MUSYNC-212), checked in the service layer like the
// other conditional rules in this codebase. Every method returns the message
// for a 400, or null when the input is valid.
public final class CatalogItemValidator {

    static final int MAX_WEAPON_DAMAGES = 2;

    // numeric(10,2) holds at most 99,999,999.99.
    private static final BigDecimal VALUE_LIMIT = new BigDecimal("100000000");

    private CatalogItemValidator() {
    }

    // Which parts a request may contain for an item of the given category.
    public static String validateRequestShape(ItemCategory category, CatalogItemRequestDTO request) {
        if (category == null) {
            return "category is required";
        }
        boolean hasArmor = request.getArmor() != null;
        boolean hasWeapon = request.getWeapon() != null;
        boolean hasItemType = request.getItemType() != null;
        return switch (category) {
            case GENERAL_ITEM -> hasArmor ? armorOnly() : hasWeapon ? weaponOnly() : null;
            case ARMOR -> hasWeapon ? weaponOnly() : hasItemType ? itemTypeOnly() : null;
            case WEAPON -> hasArmor ? armorOnly() : hasItemType ? itemTypeOnly() : null;
        };
    }

    // The item as it would be saved, after the request was merged in.
    public static String validate(CatalogItem item) {
        if (item.getName() == null || item.getName().isBlank()) {
            return "name is required";
        }
        if (item.getCategory() == null) {
            return "category is required";
        }
        if (item.getRarity() == null) {
            return "rarity is required";
        }
        if (item.getWeight() != null && item.getWeight() < 0) {
            return "weight must not be negative";
        }
        String valueError = validateValue(item.getValue());
        if (valueError != null) {
            return valueError;
        }
        return switch (item.getCategory()) {
            case GENERAL_ITEM -> validateGeneralItem(item);
            case ARMOR -> validateArmor(item);
            case WEAPON -> validateWeapon(item);
        };
    }

    private static String validateValue(BigDecimal value) {
        if (value == null) {
            return null;
        }
        if (value.signum() < 0) {
            return "value must not be negative";
        }
        if (value.stripTrailingZeros().scale() > 2) {
            return "value can have at most 2 decimal places";
        }
        if (value.compareTo(VALUE_LIMIT) >= 0) {
            return "value must be less than 100000000";
        }
        return null;
    }

    private static String validateGeneralItem(CatalogItem item) {
        if (item.getItemType() == null) {
            return "itemType is required for GENERAL_ITEM items";
        }
        if (item.getArmorStats() != null) {
            return armorOnly();
        }
        if (item.getWeaponStats() != null) {
            return weaponOnly();
        }
        return null;
    }

    private static String validateArmor(CatalogItem item) {
        if (item.getItemType() != null) {
            return itemTypeOnly();
        }
        if (item.getWeaponStats() != null) {
            return weaponOnly();
        }
        ItemArmorStats armor = item.getArmorStats();
        if (armor == null || armor.getBaseArmor() == null) {
            return "baseArmorId is required for ARMOR items";
        }
        if (armor.getBaseArmor().getArmorType() == ArmorType.SHIELD) {
            return "shields are not supported yet";
        }
        if (armor.getBaseAc() < 0) {
            return "baseAC must not be negative";
        }
        if (armor.getMaxAbilityBonus() != null && armor.getMaxAbilityBonus() < 0) {
            return "maxAbilityBonus must not be negative";
        }
        if (armor.getStrRequirement() != null && armor.getStrRequirement() < 0) {
            return "strRequirement must not be negative";
        }
        return null;
    }

    private static String validateWeapon(CatalogItem item) {
        if (item.getItemType() != null) {
            return itemTypeOnly();
        }
        if (item.getArmorStats() != null) {
            return armorOnly();
        }
        ItemWeaponStats weapon = item.getWeaponStats();
        if (weapon == null || weapon.getBaseWeapon() == null) {
            return "baseWeaponId is required for WEAPON items";
        }
        if (weapon.getAttackAbility() == null) {
            return "attackAbility is required for WEAPON items";
        }
        String rangeError = validateRanges(weapon);
        if (rangeError != null) {
            return rangeError;
        }
        if ((weapon.getVersatileDie() == null) != (weapon.getVersatileAmount() == null)) {
            return "versatileDie and versatileAmount must be set together";
        }
        if (weapon.getVersatileAmount() != null && weapon.getVersatileAmount() < 0) {
            return "versatileAmount must not be negative";
        }
        return validateDamages(weapon);
    }

    private static String validateRanges(ItemWeaponStats weapon) {
        if (weapon.getNormalRange() != null && weapon.getNormalRange() < 0) {
            return "normalRange must not be negative";
        }
        if (weapon.getLongRange() != null) {
            if (weapon.getNormalRange() == null) {
                return "longRange requires normalRange";
            }
            if (weapon.getLongRange() < weapon.getNormalRange()) {
                return "longRange must be at least normalRange";
            }
        }
        return null;
    }

    private static String validateDamages(ItemWeaponStats weapon) {
        if (weapon.getDamages().size() > MAX_WEAPON_DAMAGES) {
            return "a weapon can have at most two damages";
        }
        for (WeaponDamage damage : weapon.getDamages()) {
            if (damage.getDie() == null || damage.getAmount() == null || damage.getDamageType() == null) {
                return "die, amount and damageType are required for every damage";
            }
            if (damage.getAmount() < 0) {
                return "damage amount must not be negative";
            }
        }
        return null;
    }

    private static String armorOnly() {
        return "armor fields are only allowed for ARMOR items";
    }

    private static String weaponOnly() {
        return "weapon fields are only allowed for WEAPON items";
    }

    private static String itemTypeOnly() {
        return "itemType is only allowed for GENERAL_ITEM items";
    }
}
