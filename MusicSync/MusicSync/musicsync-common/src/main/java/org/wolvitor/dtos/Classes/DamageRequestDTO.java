package org.wolvitor.dtos.Classes;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class DamageRequestDTO {
    private DamageDie die;
    private Integer amount;
    private Integer baseDamage;
    private DamageTypes damageType;
}
