package org.wolvitor.Spells.startup;

import org.wolvitor.enums.Ability;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.ValueSource;

// Mirrors org.wolvitor.Classes.entities.Damage's own fields exactly (minus
// id/action/spell/scalingRows, which are DB-only concerns) -- one row per
// SeedSpell.damages() entry.
public record SeedDamage(DamageDie die, int amount, Integer baseDamage, DamageTypes damageType,
                          ValueSource valueSource, Ability abilityRef, Integer castQuantity) {
}
