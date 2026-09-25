package org.wolvitor.dtos.Classes;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;

import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class DamageDTO {
    private Long id;
    private DamageDie die;
    private int amount;
    private Integer baseDamage;
    private DamageTypes damageType;

    // Seeding spec D7: per-class-level damage steps (Task 6).
    private List<DamageScalingRowDTO> scalingRows;
}
