package org.wolvitor.dtos.CharacterSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class CharacterSpellDTO {
    private Long id;
    private Long spellId;
    private String spellName;
    private boolean known;
    private boolean prepared;
}
