package org.wolvitor.CharacterSheet.derived;

import org.wolvitor.Modifications.entities.Modification;

import java.util.List;

// One derived sheet value and every modification that went into it: stored
// rows (MANUAL, incl. the import adjustment) and transient PASSIVE ones built
// from the character's active features.
public record Derived(int value, List<Modification> modifications) {
}
