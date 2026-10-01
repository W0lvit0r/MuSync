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
    // GENERAL | CLASS | SPECIES | ABILITIES
    private String tab;
    // e.g. "name", "classes[1].level", "abilities.STR"
    private String field;
    private String message;
}
