package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
public class CharacterSpellDTO {
    private Long id;
    private Long spellId;
    private String spellName;
    private boolean known;
    private boolean prepared;
    private Long classId;
    private String className;

    // Who last changed this row and when, copied straight from
    // CharacterSpell: null on both for a row nobody has changed since those
    // columns existed. The acting user's id, not a name -- the spellbook
    // (SpellbookEntryDTO.changedBy*) is where a non-owner's change is
    // rendered by name; the spells routes only have to report the fact, so
    // that a DM's edit is not invisible to their callers.
    private Long lastModifiedBy;
    private Instant lastModifiedAt;

    // Hand-written rather than @AllArgsConstructor: the previous all-args
    // constructor's 5-arg shape is relied on by existing callers and tests
    // (CharacterSpellService, CharacterSpellControllerTest) -- widening it
    // would break every one of them. classId/className and the
    // lastModified* trail are set with setters instead. Same pattern as
    // CharacterSpell.java.
    public CharacterSpellDTO(Long id, Long spellId, String spellName, boolean known, boolean prepared) {
        this.id = id;
        this.spellId = spellId;
        this.spellName = spellName;
        this.known = known;
        this.prepared = prepared;
    }
}
