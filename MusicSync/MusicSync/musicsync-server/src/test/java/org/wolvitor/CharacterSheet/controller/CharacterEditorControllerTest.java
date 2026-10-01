package org.wolvitor.CharacterSheet.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.wolvitor.CharacterSheet.services.CharacterCatalogService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.CharacterSheet.CatalogClassDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterCatalogDTO;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CharacterEditorController.class)
class CharacterEditorControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CharacterCatalogService characterCatalogService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    @Test
    void catalogPassesIdsThroughAndReturnsBody() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        CatalogClassDTO fighter = new CatalogClassDTO();
        fighter.setName("Fighter");
        CharacterCatalogDTO dto = new CharacterCatalogDTO();
        dto.setClasses(List.of(fighter));
        dto.setSpecies(List.of());
        doReturn(ResponseEntity.ok(dto)).when(characterCatalogService).catalog(4L, 9L);

        mockMvc.perform(get("/api/4/character-catalog").param("userId", "9"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.classes[0].name").value("Fighter"));
    }

    @Test
    void catalogReturnsForbiddenFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(403).body(Map.of("message", "nope")))
                .when(characterCatalogService).catalog(4L, 9L);

        mockMvc.perform(get("/api/4/character-catalog").param("userId", "9"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("nope"));
    }
}
