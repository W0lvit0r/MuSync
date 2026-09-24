package org.wolvitor.dtos.Feats;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.FeatPrerequisiteType;
import org.wolvitor.enums.ProficiencyCategory;

import java.util.List;

// One prerequisite in a feat request (D9). Fields that don't belong to the
// type are ignored.
@Getter
@Setter
@NoArgsConstructor
public class FeatPrerequisiteRequestDTO {
    private FeatPrerequisiteType type;
    private Integer value;
    private List<Ability> abilities;
    private ProficiencyCategory proficiencyCategory;
    // A constant name of the category's enum, e.g. "MEDIUM_ARMOR".
    private String proficiencyValue;
    private Long requiredFeatId;
    private String text;
}
