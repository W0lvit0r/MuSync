package org.wolvitor.dtos.CharacterSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;

// B2a P7: one score increase a character's feat gives through a "+1" pick,
// so the editor's Abilities tab can name the feat.
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class FeatScoreIncreaseDTO {
    private String featName;
    private Ability ability;
    private int amount;
}
