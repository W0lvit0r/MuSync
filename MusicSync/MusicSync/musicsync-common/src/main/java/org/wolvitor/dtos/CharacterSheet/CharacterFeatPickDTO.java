package org.wolvitor.dtos.CharacterSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.FeatPickValueType;

// One pick of a character's feat (D18, A9). value: the option's or spell's
// name, or the ability's enum name ("CON"); null when MISSING.
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CharacterFeatPickDTO {
    private Long selectionId;
    private String selectionName;
    private String value;
    private FeatPickValueType valueType;
}
