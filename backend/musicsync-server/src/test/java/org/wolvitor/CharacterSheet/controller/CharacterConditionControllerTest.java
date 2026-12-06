package org.wolvitor.CharacterSheet.controller;

import org.wolvitor.common.auth.AuthContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.wolvitor.CharacterSheet.services.CharacterConditionService;
import org.wolvitor.CharacterSheet.services.ConditionDefinitionService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.CharacterSheet.CharacterConditionDTO;
import org.wolvitor.dtos.CharacterSheet.ConditionDefinitionDTO;
import org.wolvitor.enums.Conditions;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CharacterConditionController.class)
class CharacterConditionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CharacterConditionService characterConditionService;

    @MockitoBean
    private ConditionDefinitionService conditionDefinitionService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    @Test
    void theDefinitionsRouteReturnsTheConditionVocabulary() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        ConditionDefinitionDTO definition = new ConditionDefinitionDTO(Conditions.BLINDED, "Blinded", "...");
        when(conditionDefinitionService.getDefinitions()).thenReturn(List.of(definition));

        mockMvc.perform(get("/api/conditions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].condition").value("BLINDED"))
                .andExpect(jsonPath("$[0].label").value("Blinded"));
    }

    @Test
    void theReadRoutePassesCampaignUserAndCharacterThrough() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        CharacterConditionDTO condition = new CharacterConditionDTO();
        doReturn(ResponseEntity.ok(List.of(condition)))
                .when(characterConditionService).listCharacterConditions(1L, 5L, 7L);

        mockMvc.perform(get("/api/1/characters/7/conditions").requestAttr(AuthContext.CURRENT_USER_ID, 5L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").exists());
    }

    @Test
    void serviceErrorsPassThrough() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "nope")))
                .when(characterConditionService).listCharacterConditions(1L, 6L, 7L);

        mockMvc.perform(get("/api/1/characters/7/conditions").requestAttr(AuthContext.CURRENT_USER_ID, 6L))
                .andExpect(status().isForbidden());
    }

    @Test
    void thePutRouteAppliesTheCondition() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(List.of(new CharacterConditionDTO())))
                .when(characterConditionService).setCondition(1L, 5L, 7L, "PRONE", true);

        mockMvc.perform(put("/api/1/characters/7/conditions/PRONE").requestAttr(AuthContext.CURRENT_USER_ID, 5L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").exists());
    }

    @Test
    void theDeleteRouteUnappliesTheCondition() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(List.of(new CharacterConditionDTO())))
                .when(characterConditionService).setCondition(1L, 5L, 7L, "PRONE", false);

        mockMvc.perform(delete("/api/1/characters/7/conditions/PRONE").requestAttr(AuthContext.CURRENT_USER_ID, 5L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").exists());
    }
}
