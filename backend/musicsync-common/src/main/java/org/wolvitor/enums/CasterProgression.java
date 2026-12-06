package org.wolvitor.enums;

// How a class's levels convert into spell slots.
//
// HALF and HALF_UP are separate members because Artificer rounds UP where
// Paladin and Ranger round down, in both the single-class and multiclass
// rules. PACT is excluded from the multiclass sum entirely -- Warlock
// slots are a separate pool, not additional slots in the shared one.
//
// THIRD exists for homebrew only. The SRD's third-casters are subclasses
// (Eldritch Knight, Arcane Trickster) and no subclass entity exists in
// this codebase; a DM who needs one creates a campaign class with THIRD
// and links the character's class entry to it.
public enum CasterProgression {
    NONE, FULL, HALF, HALF_UP, THIRD, PACT
}
