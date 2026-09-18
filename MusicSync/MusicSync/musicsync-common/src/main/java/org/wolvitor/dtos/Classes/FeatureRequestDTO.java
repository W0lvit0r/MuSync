package org.wolvitor.dtos.Classes;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.RegainAt;

@Getter
@Setter
@NoArgsConstructor
public class FeatureRequestDTO {
    private Integer level;
    private String description;

    // Short display label (BE-1). Set via its setter, like requiresAttunement
    // on ActionRequestDTO -- the hand-written constructor keeps the
    // parameter list callers use.
    private String name;

    private Integer maxUses;
    private RegainAt regainAt;

    // Hand-written instead of @AllArgsConstructor: keeps the parameter list
    // existing callers use; name is set via its setter.
    public FeatureRequestDTO(Integer level, String description, Integer maxUses, RegainAt regainAt) {
        this.level = level;
        this.description = description;
        this.maxUses = maxUses;
        this.regainAt = regainAt;
    }
}
