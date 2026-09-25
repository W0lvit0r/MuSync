package org.wolvitor.enums;

// Seeding spec D3: how a Feature's max uses are computed.
//   FLAT             usesFlat is the literal number (the old maxUses).
//   ABILITY_MODIFIER the owning character's usesAbility modifier,
//                    plus usesFlat when set (Divine Sense = CHA mod + 1),
//                    clamped at a minimum of 1 by the reader.
//   PER_LEVEL        usesPerLevelMultiplier x the root's level basis
//                    (class level for class/subclass features, total
//                    character level for species/feat features).
// feature_use_rows override the formula from their level on (carry-forward,
// like SpellUpcastRow); a row's null maxUses means UNLIMITED.
public enum UsesSource {
    FLAT, ABILITY_MODIFIER, PER_LEVEL
}
