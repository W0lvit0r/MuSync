package org.wolvitor.dtos.Feats;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.FeatPrerequisiteType;
import org.wolvitor.enums.ProficiencyCategory;

import java.util.List;

// One prerequisite (D9); only the fields of its type are set.
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class FeatPrerequisiteDTO {
    private Long id;
    private FeatPrerequisiteType type;
    private Integer value;
    private List<Ability> abilities;
    private ProficiencyCategory proficiencyCategory;
    private String proficiencyValue;
    private Long requiredFeatId;
    private String requiredFeatName;
    private String text;
}
