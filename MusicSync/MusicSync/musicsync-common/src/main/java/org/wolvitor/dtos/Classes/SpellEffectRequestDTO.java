package org.wolvitor.dtos.Classes;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SpellAccessType;

@Getter
@Setter
@NoArgsConstructor
public class SpellEffectRequestDTO extends EffectRequestDTO {
    private Long spellId;
    private SpellAccessType accessType;
    private Integer maxUses;
    private RegainAt regainAt;

    // Only meaningful when accessType is LIMITED (Task 5). Null = 1
    // (SpellEffect.useCost's own default).
    private Integer useCost;
}
