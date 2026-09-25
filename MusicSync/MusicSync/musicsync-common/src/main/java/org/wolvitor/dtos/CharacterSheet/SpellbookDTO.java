package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

// Everything a character sheet needs to render the Spells tab, in one read.
//
// Deliberately no @AllArgsConstructor: a positional constructor on a DTO
// this epic keeps adding fields to is how seven call sites have already
// broken. Callers use the setters.
@Getter
@Setter
@NoArgsConstructor
public class SpellbookDTO {

    // The derived slot pools. Always present, zero-filled for a
    // non-caster -- see SpellSlotsDTO.
    private SpellSlotsDTO slots;

    // One entry per CASTING class entry, in class-entry id order. A class
    // entry whose progression is NONE is not listed: it has no budget, no
    // DC and no spell list.
    private List<SpellbookClassDTO> classes = new ArrayList<>();

    // The character's prepared spells, each carrying the class entry it was
    // prepared through.
    private List<SpellbookEntryDTO> prepared = new ArrayList<>();

    // The spells this character could prepare: the intersection of the
    // campaign's spell lists with the character's own classes, one entry
    // per (class entry, spell). Empty is a real state for a caster whose DM
    // has not built a list yet -- read it together with `caster`, never
    // instead of it.
    private List<SpellbookEntryDTO> available = new ArrayList<>();

    // E2 task 4: spells the character has through a feature or an attuned
    // item's passive, never through their own CharacterSpell rows -- so this
    // NEVER joins `prepared` (budget honesty: SpellBudgetCalculator counts
    // `prepared` alone). Ordered by spell name then spellEffectId.
    private List<GrantedSpellDTO> granted = new ArrayList<>();

    // Whether this character can cast at all: false only when every class
    // entry resolves to CasterProgression.NONE. Computed here so the rule
    // lives in one place; the frontend hides the Spells buttons on this
    // flag alone and never re-derives it.
    //
    // Named `caster`, not `isCaster` -- Lombok's is-prefix getter
    // special-casing is a known Jackson footgun in this codebase. Lombok
    // generates isCaster()/setCaster(boolean), so the wire name is
    // "caster".
    private boolean caster;
}
