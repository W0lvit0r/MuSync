package org.wolvitor.dtos.Inventory;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.WeaponMastery;
import org.wolvitor.enums.WeaponProperty;
import org.wolvitor.enums.WeaponType;

import java.math.BigDecimal;
import java.util.List;

// damage null = the weapon deals no damage (Net). value in gold pieces.
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class BaseWeaponDTO {
    private Long id;
    private WeaponType weaponType;
    // D&D Beyond display name, e.g. "Crossbow, Light".
    private String name;
    private boolean martial;
    private boolean ranged;
    private WeaponDamageDTO damage;
    // Sorted in WeaponProperty declaration order.
    private List<WeaponProperty> properties;
    private Integer normalRange;
    private Integer longRange;
    private DamageDie versatileDie;
    private Integer versatileAmount;
    private double weight;
    private BigDecimal value;
    // Fixed per weapon type in the 2024 rules; null = no mastery (the Net).
    private WeaponMastery mastery;
}
