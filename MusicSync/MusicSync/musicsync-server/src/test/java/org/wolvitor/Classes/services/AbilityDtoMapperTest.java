package org.wolvitor.Classes.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.dtos.Classes.ActionDTO;
import org.wolvitor.enums.ActionType;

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
}
