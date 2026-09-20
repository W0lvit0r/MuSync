package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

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

    // Hand-written rather than @AllArgsConstructor: the previous all-args
    // constructor's 5-arg shape is relied on by existing callers and tests
    // (CharacterSpellService, CharacterSpellControllerTest) -- widening it
    // would break every one of them. classId/className are set with
    // setters instead. Same pattern as CharacterSpell.java.
    public CharacterSpellDTO(Long id, Long spellId, String spellName, boolean known, boolean prepared) {
        this.id = id;
        this.spellId = spellId;
        this.spellName = spellName;
        this.known = known;
        this.prepared = prepared;
    }
}
