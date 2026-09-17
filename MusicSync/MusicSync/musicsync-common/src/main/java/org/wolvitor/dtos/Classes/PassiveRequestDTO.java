package org.wolvitor.dtos.Classes;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class PassiveRequestDTO {
    private String name;
    private String description;
    private List<EffectRequestDTO> effects;

    // Item routes only; class routes reject true.
    private Boolean requiresAttunement;

    // Hand-written instead of @AllArgsConstructor: keeps the parameter list
    // existing callers use; requiresAttunement is set via its setter.
    public PassiveRequestDTO(String name, String description, List<EffectRequestDTO> effects) {
        this.name = name;
        this.description = description;
        this.effects = effects;
    }
}
