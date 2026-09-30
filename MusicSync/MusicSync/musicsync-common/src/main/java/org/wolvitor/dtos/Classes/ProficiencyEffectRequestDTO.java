package org.wolvitor.dtos.Classes;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;

// Derived-sheet-values D10. value is an enum constant name for
// ARMOR/WEAPON/TOOL/LANGUAGE; skillDefinitionId is set for SKILL instead.
@Getter
@Setter
@NoArgsConstructor
public class ProficiencyEffectRequestDTO extends EffectRequestDTO {
    private ProficiencyCategory category;
    private String value;
    private Long skillDefinitionId;
    private ProficencyLevel level;
    private Boolean firstClassOnly;
}
