package org.wolvitor.dtos.Spells;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DurationUnit;

// The values in effect at one cast level, after the base spell and every
// applicable upcast row have been folded together. Every field is boxed,
// so an upcast row that leaves a column alone stays distinguishable from
// one that sets it to zero.
//
// FOUR FIELDS CAN NEVER BE NULL, because the entity they come from cannot
// express absence. Do not read a null check on these as "the spell has no
// such value" -- it is always false:
//
//   dieAmount   -- Damage.amount is a primitive int
//   duration    -- Spell.duration is a primitive int
//   concentration -- Spell.concentration is a primitive boolean
//   targetCount -- Integer, but nullable = false and initialised to 1
//
// concentration and targetCount are harmless: false and 1 are meaningful
// values, not sentinels. The other two are genuinely ambiguous against a
// real zero, so consumers must test the companion field instead:
//
//   duration  -> meaningful only when durationUnit != null
//   dieAmount -> meaningful only when dieType != null && dieType != NONE
//                (dieType == NONE means flat damage only; read flatDamage)
//
// The remaining fields -- dieType, flatDamage, quantityOfCasts, areaSize
// -- are genuinely nullable, and a null there does mean "no such value".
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
