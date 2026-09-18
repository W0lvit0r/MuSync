package org.wolvitor.dtos.Classes;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.RegainAt;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class FeatureDTO {
    private Long id;
    private int level;
    private String description;

    // Short display label (BE-1). Set via its setter, like requiresAttunement
    // on ActionDTO -- the hand-written constructor keeps the parameter list
    // callers use.
    private String name;

    private Integer maxUses;
    private RegainAt regainAt;
    private List<ActionDTO> actions;
    private List<PassiveDTO> passives;

    // Hand-written instead of @AllArgsConstructor: keeps the parameter list
    // existing callers use; name is set via its setter.
    public FeatureDTO(Long id, int level, String description, Integer maxUses, RegainAt regainAt,
                       List<ActionDTO> actions, List<PassiveDTO> passives) {
        this.id = id;
        this.level = level;
        this.description = description;
        this.maxUses = maxUses;
        this.regainAt = regainAt;
        this.actions = actions;
        this.passives = passives;
    }
}
