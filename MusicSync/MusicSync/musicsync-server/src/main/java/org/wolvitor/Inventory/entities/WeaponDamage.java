package org.wolvitor.Inventory.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;

// One damage entry of a weapon item: amount x die + baseDamage (flat). Same
// shape as Classes' Damage, which the weapon's attack Action gets a copy of.
@Embeddable
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class WeaponDamage {

    @Enumerated(EnumType.STRING)
    @Column(name = "die", nullable = false)
    private DamageDie die;

    @Column(name = "amount", nullable = false)
    private Integer amount;

    @Column(name = "base_damage")
    private Integer baseDamage;

    @Enumerated(EnumType.STRING)
    @Column(name = "damage_type", nullable = false)
    private DamageTypes damageType;
}
