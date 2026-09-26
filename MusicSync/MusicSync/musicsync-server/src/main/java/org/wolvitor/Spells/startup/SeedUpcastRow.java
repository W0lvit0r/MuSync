package org.wolvitor.Spells.startup;

import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DurationUnit;

// Mirrors org.wolvitor.Spells.entities.SpellUpcastRow's own fields exactly
// (minus id/spell, DB-only concerns). `level` is a slot level for a levelled
// spell and a character level for a cantrip -- disambiguated by the owning
// SeedSpell's own `level` (0 == cantrip), same convention as the entity.
// Every other column null means "unchanged", carried forward from the base
// spell or the previous row -- never a real zero.
public record SeedUpcastRow(int level, Integer dieAmount, DamageDie dieType, Integer flatDamage,
                             Integer quantityOfCasts, Integer targetCount, Integer duration,
                             DurationUnit durationUnit, Integer areaSize, Boolean concentration) {
}
