package org.wolvitor.enums;

// Derived, never stored. Spell keeps attackRoll and saveAbility as two
// independent fields -- that is Open5e's own shape, so the SRD import is
// lossless, and four SRD spells genuinely are both (Contagion, Ray of
// Enfeeblement, Plane Shift, Dispel Evil and Good). Storing a three-way
// enum instead would lose those four on import.
public enum SpellClassification {
    ATTACK, SAVE, BOTH, OTHER;

    public static SpellClassification of(boolean attackRoll, Ability saveAbility) {
        if (attackRoll && saveAbility != null) {
            return BOTH;
        }
        if (attackRoll) {
            return ATTACK;
        }
        return saveAbility != null ? SAVE : OTHER;
    }
}
