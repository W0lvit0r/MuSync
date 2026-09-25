package org.wolvitor.dtos.Classes;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.DamageDie;

// One class level's worth of change to a Damage's scaling (seeding spec D7),
// wire shape for DamageScalingRow. A null field means UNCHANGED at that
// level -- see the entity's own comment.
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class DamageScalingRowDTO {
    private Integer classLevel;
    private Integer amount;
    private DamageDie die;
    private Integer flatDamage;
}
