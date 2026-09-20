package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.dtos.Spells.ResolvedUpcastDTO;
import org.wolvitor.dtos.Spells.SpellDTO;

// One spell as it sits in one class's book. The same spell reached through
// two classes is two entries -- two DCs, two budgets -- and the same spell
// reached twice through ONE class is one entry.
//
// No @AllArgsConstructor on purpose -- see SpellbookDTO.
@Getter
@Setter
@NoArgsConstructor
public class SpellbookEntryDTO {

    // The full spell: mechanics, components, damages.
    private SpellDTO spell;

    // The class entry this spell belongs to in this list. Null only for a
    // prepared row imported before the class link existed -- such a row
    // renders with no DC rather than a guessed one.
    private Long classId;
    private String className;

    // True when this character has this spell prepared THROUGH THIS CLASS.
    // Always true in `prepared`; in `available` it is what lets the picker
    // render a spell as already chosen without a second round trip.
    private boolean prepared;

    // The level the `resolved` block below was computed at: the spell's own
    // level for a levelled spell, and the character's TOTAL level for a
    // cantrip (cantrip dice scale with character level, not class level).
    private int castLevel;

    // CANTRIPS ONLY -- null for every levelled spell.
    //
    // A cantrip's values at `castLevel`, after its upcast rows have been
    // folded in. SpellDTO carries only the base dice and no upcast rows at
    // all, so this is the only place the sheet can read a cantrip's real
    // number of dice. A levelled spell at its own level has no applicable
    // row, so this would only restate spell.damages and is left null.
    //
    // Four of its fields can never be null (dieAmount, duration,
    // concentration, targetCount) and two of those are ambiguous against a
    // real zero -- read ResolvedUpcastDTO's header before consuming it.
    private ResolvedUpcastDTO resolved;
}
