package org.wolvitor.dtos.Inventory;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;

// One damage entry of a weapon: amount x die + baseDamage (flat). Same field
// names as Classes' DamageDTO, so the FE can render both the same way.
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class WeaponDamageDTO {
    private DamageDie die;
    private Integer amount;
    private Integer baseDamage;
    private DamageTypes damageType;
}
