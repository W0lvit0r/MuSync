package org.wolvitor.dtos.Spells;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.ValueSource;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class SpellDamageDTO {
    private Long id;
    private DamageDie die;
    private int amount;
    private Integer baseDamage;
    private DamageTypes damageType;
    private ValueSource valueSource;
    private Ability abilityRef;
    private Integer castQuantity;
}
