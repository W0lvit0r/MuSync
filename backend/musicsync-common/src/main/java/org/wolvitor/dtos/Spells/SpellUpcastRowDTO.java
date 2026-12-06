package org.wolvitor.dtos.Spells;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DurationUnit;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class SpellUpcastRowDTO {
    private Long id;
    private Integer level;
    private Integer dieAmount;
    private DamageDie dieType;
    private Integer flatDamage;
    private Integer quantityOfCasts;
    private Integer targetCount;
    private Integer duration;
    private DurationUnit durationUnit;
    private Integer areaSize;
    private Boolean concentration;
}
