package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CharacterSheetView;
import org.wolvitor.enums.ProficencyLevel;

import java.util.Set;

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
    // The SkillDefinition.Views a standard skill was seeded with (MUSYNC-97),
    // or an empty set for a custom skill imported from a PDF (MUSYNC-100 --
    // custom skills get no Views). MUSYNC-106's Combat/Exploration/Social
    // panels group skills by membership in this set.
    private Set<CharacterSheetView> views;
}
