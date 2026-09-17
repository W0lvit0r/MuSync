package org.wolvitor.dtos.Classes;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class PassiveDTO {
    private Long id;
    private String name;
    private String description;
    private List<EffectDTO> effects;

    // Item-owned Passives only (MUSYNC-221); always false for class Features.
    private boolean requiresAttunement;

    // Hand-written instead of @AllArgsConstructor: keeps the parameter list
    // existing callers use; requiresAttunement is set via its setter.
    public PassiveDTO(Long id, String name, String description, List<EffectDTO> effects) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.effects = effects;
    }
}
