package org.wolvitor.dtos.CharacterSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class SkillDefinitionDTO {
    private Long id;
    private String name;
    private Ability mainAbility;
}
