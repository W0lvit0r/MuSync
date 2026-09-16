package org.wolvitor.CharacterSheet.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.wolvitor.CharacterSheet.services.SkillDefinitionService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.CharacterSheet.SkillDefinitionDTO;
import org.wolvitor.enums.Ability;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SkillDefinitionController.class)
class SkillDefinitionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SkillDefinitionService skillDefinitionService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    @Test
    void listSkillDefinitionsReturnsThem() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(List.of(new SkillDefinitionDTO(1L, "Athletics", Ability.STR))))
                .when(skillDefinitionService).listSkillDefinitions();

        mockMvc.perform(get("/api/skill-definitions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Athletics"))
                .andExpect(jsonPath("$[0].mainAbility").value("STR"));
    }
}
