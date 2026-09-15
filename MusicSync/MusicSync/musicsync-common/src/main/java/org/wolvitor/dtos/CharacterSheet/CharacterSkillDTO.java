package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ProficencyLevel;

@Getter
@Setter
@NoArgsConstructor
public class CharacterSkillDTO {
    private Long id;
    private Long skillDefinitionId;
    private String skillName;
    private Ability mainAbility;
    private Ability governingAbility;
    private CalculatedValueDTO modifier;
    private ProficencyLevel proficiency;
    private boolean disadvantage;
}
