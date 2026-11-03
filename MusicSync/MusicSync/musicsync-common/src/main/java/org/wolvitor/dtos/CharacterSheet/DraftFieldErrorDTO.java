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
    // GENERAL | CLASS | SPECIES | ABILITIES | FEATS | SPELLS | BACKGROUND
    private String tab;
    // e.g. "name", "classes[1].level", "abilities.STR", "feats[0].picks[12]",
    // "classes[1].spells[87]" (one chosen spell), "classes[1].spells" (the entry's list),
    // "background.backgroundId", "background.replacements[0]", "background.equipment[1]"
    private String field;
    private String message;
}
