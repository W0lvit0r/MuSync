package org.wolvitor.dtos.Inventory;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.WeaponMastery;
import org.wolvitor.enums.WeaponProperty;
import org.wolvitor.enums.WeaponType;

import java.util.List;

// Weapon values of a WEAPON item. weaponType/martial/ranged come from the
// base weapon it was created from. properties are sorted in WeaponProperty
// declaration order; damages keep their order (at most two).
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class WeaponStatsDTO {
    private Long baseWeaponId;
    private WeaponType weaponType;
    private boolean martial;
    private boolean ranged;
    private Ability attackAbility;
    private int attackModifier;
    private List<WeaponProperty> properties;
    private Integer normalRange;
    private Integer longRange;
    private DamageDie versatileDie;
    private Integer versatileAmount;
    private List<WeaponDamageDTO> damages;
    // Null = this weapon has no mastery. Copied from the base weapon on
    // create; a homebrew item may override it.
    private WeaponMastery mastery;
}
