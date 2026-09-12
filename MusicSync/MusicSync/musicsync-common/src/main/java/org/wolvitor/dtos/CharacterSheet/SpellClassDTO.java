package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;

@Getter
@Setter
@NoArgsConstructor
public class SpellClassDTO {
    private Long id;
    private String name;
    private Ability spellcastingAbility;
    private Integer spellSaveDC;
    private Integer spellAttackBonus;
}
