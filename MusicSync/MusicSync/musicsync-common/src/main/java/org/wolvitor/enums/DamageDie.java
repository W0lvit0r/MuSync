package org.wolvitor.enums;

// A separate enum from the existing Die (used by ClassDefinition.hitDie
// for character-sheet hit dice, which has no NONE value and carries an
// int sides field) -- per the epic's explicit ask for a Die enum that
// includes NONE (a Damage with no die, i.e. flat damage only). Same
// naming precedent as the existing Die/DieType split.
public enum DamageDie {
    NONE, D4, D6, D8, D10, D12, D20
}
