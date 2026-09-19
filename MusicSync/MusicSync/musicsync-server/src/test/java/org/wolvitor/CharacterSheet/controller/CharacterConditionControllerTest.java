package org.wolvitor.CharacterSheet.controller;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.services.CharacterConditionService;
import org.wolvitor.dtos.CharacterSheet.CharacterConditionDTO;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CharacterConditionControllerTest {

    @Mock
    private CharacterConditionService characterConditionService;

    @InjectMocks
    private CharacterConditionController controller;

    @Test
    void theReadRoutePassesCampaignUserAndCharacterThrough() {
        ResponseEntity<?> expected = ResponseEntity.ok(List.of(new CharacterConditionDTO()));
        when(characterConditionService.listCharacterConditions(1L, 5L, 7L)).thenAnswer(i -> expected);

        ResponseEntity<?> response = controller.listCharacterConditions(1L, 7L, 5L);

        assertThat(response).isSameAs(expected);
        verify(characterConditionService).listCharacterConditions(1L, 5L, 7L);
    }
}
