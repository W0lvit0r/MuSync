package org.wolvitor.enums;

// Every DamageTypes value plus every Conditions value, flattened into one
// enum -- what a Character's DefenseEntry actually points at, since a
// resistance/immunity/vulnerability can target either kind of thing. The
// overlap with DamageTypes/Conditions is deliberate duplication (MUSYNC-97
// asks for four separate enums), not an oversight.
public enum Defendables {
    ACID, BLUDGEONING, COLD, FIRE, FORCE, LIGHTNING, NECROTIC,
    PIERCING, POISON, PSYCHIC, RADIANT, SLASHING, THUNDER,
    BLINDED, CHARMED, DEAFENED, EXHAUSTION, FRIGHTENED, GRAPPLED,
    INCAPACITATED, INVISIBLE, PARALYZED, PETRIFIED, POISONED, PRONE,
    RESTRAINED, STUNNED, UNCONSCIOUS
}
