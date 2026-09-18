package org.wolvitor.Inventory.services;

import org.springframework.stereotype.Component;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Inventory.entities.BaseWeapon;
import org.wolvitor.Inventory.entities.ItemWeaponStats;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.ItemCategory;
import org.wolvitor.enums.WeaponProperty;

import java.util.ArrayList;

// Every WEAPON item owns exactly one attack Action that mirrors its weapon
// values (MUSYNC-230). Creates it on first use and updates it afterwards; it
// is saved through CatalogItem.actions' cascade. versatileDamage doesn't get
// a second Action (deferred).
@Component
public class WeaponAttackActionSync {

    static final int MELEE_RANGE = 5;
    static final int REACH_RANGE = 10;

    // Weapon attack names are exempt from the request-path "name is required
    // / at most 120 characters" validation by design -- this path must never
    // throw -- so a legal (up to 255-char) item name is truncated to fit the
    // Action's 120-char column instead of being rejected.
    private static final int MAX_NAME_LENGTH = 120;

    private static String truncatedName(CatalogItem item) {
        String name = item.getName();
        return name != null && name.length() > MAX_NAME_LENGTH ? name.substring(0, MAX_NAME_LENGTH) : name;
    }

    public void sync(CatalogItem item) {
        if (item.getCategory() != ItemCategory.WEAPON || item.getWeaponStats() == null) {
            return;
        }
        ItemWeaponStats stats = item.getWeaponStats();
        Action attack = item.getActions().stream()
                .filter(Action::isWeaponAttack)
                .findFirst()
                .orElseGet(() -> newWeaponAttack(item));

        attack.setActionType(ActionType.ACTION);
        attack.setAttack(true);
        attack.setDescription(item.getName());
        attack.setName(truncatedName(item));
        attack.setParentAction(null);
        attack.setMainAbility(stats.getAttackAbility());
        attack.setAttackModifier(stats.getAttackModifier());
        attack.setRange(rangeOf(stats));
        // Instantaneous.
        attack.setDurationAmount(null);
        attack.setDurationUnit(null);
        attack.setRequiresAttunement(false);
        attack.getDamages().clear();
        stats.getDamages().forEach(damage -> attack.getDamages().add(new Damage(null, attack, damage.getDie(),
                damage.getAmount(), damage.getBaseDamage(), damage.getDamageType())));
    }

    // Ranged base weapons: the normal range (5 ft if it was cleared). Melee
    // base weapons attack in melee even when they can be thrown (a Dagger's
    // 20/60 is its throwing range; throwing is a separate attack mode, like
    // versatile, that doesn't get its own Action yet): 10 ft with REACH, else
    // 5 ft. Stats without a base weapon count as melee.
    static int rangeOf(ItemWeaponStats stats) {
        BaseWeapon base = stats.getBaseWeapon();
        if (base != null && base.isRanged()) {
            return stats.getNormalRange() != null ? stats.getNormalRange() : MELEE_RANGE;
        }
        return stats.getProperties().contains(WeaponProperty.REACH) ? REACH_RANGE : MELEE_RANGE;
    }

    private static Action newWeaponAttack(CatalogItem item) {
        Action attack = new Action(null, null, ActionType.ACTION, true, item.getName(), null, null, null, null, null,
                new ArrayList<>());
        attack.setName(truncatedName(item));
        attack.setCatalogItem(item);
        attack.setWeaponAttack(true);
        item.getActions().add(attack);
        return attack;
    }
}
