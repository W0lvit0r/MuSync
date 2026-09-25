package org.wolvitor.dtos.Classes;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SpellAccessType;

@Getter
@Setter
@NoArgsConstructor
public class SpellEffectDTO extends EffectDTO {
    private Long spellId;
    private SpellAccessType accessType;
    private Integer maxUses;
    private RegainAt regainAt;

    // Mirrors SpellEffect.useCost (Task 5); only meaningful when accessType
    // is LIMITED.
    private int useCost;
}
