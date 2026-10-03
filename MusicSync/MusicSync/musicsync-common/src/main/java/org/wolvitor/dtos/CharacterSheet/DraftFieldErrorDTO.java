package org.wolvitor.dtos.CharacterSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class DraftFieldErrorDTO {
    // GENERAL | CLASS | SPECIES | ABILITIES | FEATS
    private String tab;
    // e.g. "name", "classes[1].level", "abilities.STR", "feats[0].picks[12]"
    private String field;
    private String message;
}
