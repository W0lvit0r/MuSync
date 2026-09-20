package org.wolvitor.enums;

// HEALING is deliberately a member of DamageTypes rather than a separate
// enum or a boolean: healing spells otherwise need a parallel structure
// identical to Damage in every other respect. The enum name is then
// slightly inaccurate; it is NOT renamed, because renaming would churn
// every existing weapon, feature and catalog-item call site for no
// functional gain.
public enum DamageTypes {
    ACID, BLUDGEONING, COLD, FIRE, FORCE, LIGHTNING, NECROTIC,
    PIERCING, POISON, PSYCHIC, RADIANT, SLASHING, THUNDER, HEALING
}
