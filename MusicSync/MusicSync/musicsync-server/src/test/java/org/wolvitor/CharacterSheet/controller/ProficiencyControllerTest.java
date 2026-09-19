package org.wolvitor.CharacterSheet.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.wolvitor.CharacterSheet.services.ProficiencyLabelService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.enums.ArmorProficiency;
import org.wolvitor.enums.Language;
import org.wolvitor.enums.ToolProficiency;
import org.wolvitor.enums.WeaponProficiency;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// MUSYNC-250. The real ProficiencyLabelService is imported rather than
// mocked: the point of this endpoint is that the wire format actually
// carries every enum constant, and a mocked service would let the route
// pass while shipping an empty body.
@WebMvcTest(ProficiencyController.class)
@Import(ProficiencyLabelService.class)
class ProficiencyControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    @Test
    void labelsEndpointReturnsEveryConstantOfAllFourEnums() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);

        mockMvc.perform(get("/api/proficiencies/labels"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.armorProficiencies.*", hasSize(ArmorProficiency.values().length)))
                .andExpect(jsonPath("$.weaponProficiencies.*", hasSize(WeaponProficiency.values().length)))
                .andExpect(jsonPath("$.toolProficiencies.*", hasSize(ToolProficiency.values().length)))
                .andExpect(jsonPath("$.languages.*", hasSize(Language.values().length)));
    }

    @Test
    void labelsEndpointServesThePhbDisplayStringForEachCategory() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);

        mockMvc.perform(get("/api/proficiencies/labels"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.armorProficiencies.HEAVY_ARMOR").value("Heavy Armor"))
                .andExpect(jsonPath("$.weaponProficiencies.CROSSBOW_LIGHT").value("Crossbow, Light"))
                .andExpect(jsonPath("$.toolProficiencies.ALCHEMISTS_SUPPLIES").value("Alchemist's Supplies"))
                .andExpect(jsonPath("$.languages.THIEVES_CANT").value("Thieves' Cant"));
    }
}
