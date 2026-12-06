package org.wolvitor.dtos.Classes;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.UsesSource;

import java.util.List;

// Body of POST .../features/{choiceId}/options (Subclasses D2). No level and
// no kind: an OPTION always takes its CHOICE parent's level. Options can
// have their own uses (D3), validated through the same
// FeatureTreeOperations.validateUses as FeatureRequestDTO.
@Getter
@Setter
@NoArgsConstructor
public class OptionRequestDTO {
    private String name;
    private String description;
    private Integer maxUses;
    private RegainAt regainAt;

    // Seeding spec D3: the uses formula, set via setters like the legacy
    // fields above -- @AllArgsConstructor was dropped here (model-extensions
    // Task 4) so these additions don't widen the 4-arg constructor the
    // ~15 existing callers use.
    private UsesSource usesSource;
    private Integer usesFlat;
    private Ability usesAbility;
    private Integer usesPerLevelMultiplier;
    private List<UseRowDTO> useRows;

    public OptionRequestDTO(String name, String description, Integer maxUses, RegainAt regainAt) {
        this.name = name;
        this.description = description;
        this.maxUses = maxUses;
        this.regainAt = regainAt;
    }
}
