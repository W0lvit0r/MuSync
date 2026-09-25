package org.wolvitor.Classes.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.SpellEffect;
import org.wolvitor.dtos.Classes.ActionDTO;
import org.wolvitor.dtos.Classes.SpellEffectDTO;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.SpellAccessType;

import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;

class AbilityDtoMapperTest {

    @Test
    void theActionsNameIsCarriedOntoTheDto() {
        Action action = new Action(7L, null, ActionType.ACTION, false, "You fly into a rage.", null,
                null, null, null, null, new ArrayList<>());
        action.setName("Rage");

        ActionDTO dto = AbilityDtoMapper.toDto(action);

        assertThat(dto.getName()).isEqualTo("Rage");
        assertThat(dto.getDescription()).isEqualTo("You fly into a rage.");
    }

    // Task 5 review follow-up: useCost was added to both mappings but never
    // asserted on the resulting DTO.
    @Test
    void theActionsUseCostIsCarriedOntoTheDto() {
        Action action = new Action(7L, null, ActionType.ACTION, false, "You fly into a rage.", null,
                null, null, null, null, new ArrayList<>());
        action.setName("Rage");
        action.setUseCost(3);

        ActionDTO dto = AbilityDtoMapper.toDto(action);

        assertThat(dto.getUseCost()).isEqualTo(3);
    }

    @Test
    void theSpellEffectsUseCostIsCarriedOntoTheDto() {
        SpellEffect effect = new SpellEffect();
        effect.setId(9L);
        effect.setAccessType(SpellAccessType.LIMITED);
        effect.setUseCost(3);

        SpellEffectDTO dto = AbilityDtoMapper.toDto(effect);

        assertThat(dto.getUseCost()).isEqualTo(3);
    }
}
