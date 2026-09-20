package org.wolvitor.dtos.Spells;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DurationUnit;

// The values in effect at one cast level, after the base spell and every
// applicable upcast row have been folded together. Every field is boxed:
// a null here means the spell genuinely has no such value, and the view
// renders nothing rather than a zero.
//
// concentration is named without an is- prefix on purpose: Lombok's
// is-prefix getter special-casing is a known Jackson footgun in this
// codebase (see Spell.attackRoll).
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class ResolvedUpcastDTO {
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
