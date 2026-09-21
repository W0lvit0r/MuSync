package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.dtos.Spells.ResolvedUpcastDTO;
import org.wolvitor.dtos.Spells.SpellDTO;

import java.time.Instant;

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

    // AVAILABLE-SIDE BUCKET MARKER. True only for an entry reached through
    // the character's own CharacterSpell row with NO reachable SpellList
    // containing it -- an import, a DM grant, or a list the DM later
    // deleted. False is the default and means either of two things E4 does
    // not need to tell apart: a list-backed entry in `available`, or ANY
    // entry in `prepared`, where the list/row distinction does not apply.
    // Named "unlisted", not "isUnlisted" -- Lombok's is-prefix getter
    // special-casing is a known Jackson footgun in this codebase (see
    // Action.attack). Lombok generates isUnlisted()/setUnlisted(boolean).
    private boolean unlisted;

    // THE TRAIL (spells-views D1). The character's owner is no longer the
    // only one who can change this spellbook -- the campaign's DM can too --
    // so a player can find a spell prepared or unprepared without having
    // done it. These three fields are how the sheet says so.
    //
    // `changedByNonOwner` is true when the character's own row for this
    // entry was last changed by someone OTHER than the character's owner.
    // It is false when the row was last changed by the owner, when the row
    // has never been changed since the trail existed, and when there is no
    // row at all (a list-backed spell the character never touched) -- the
    // owner's own edits are not flagged, because "changed by yourself" on
    // every row would bury the exception this exists to show.
    //
    // When it is false, `changedByName` and `changedAt` are both null.
    // When it is true, `changedAt` is set and `changedByName` is the
    // editor's name IF it can be resolved (today: the editor is the
    // campaign's current DM), else null -- render "changed by someone else"
    // rather than a placeholder name. A null name with the flag true is a
    // normal state: the DM may since have handed the campaign over.
    //
    // Named "changedByNonOwner", not "isChangedByNonOwner" -- same Lombok /
    // Jackson footgun as `unlisted` above.
    private boolean changedByNonOwner;
    private String changedByName;
    private Instant changedAt;
}
