package org.wolvitor.Classes.controller;

import org.wolvitor.common.auth.AuthContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.wolvitor.Classes.services.SpeciesService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.Species.SpeciesDTO;
import org.wolvitor.enums.SizeEnum;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SpeciesController.class)
class SpeciesControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private SpeciesService speciesService;
    @MockitoBean private JwtInterceptor jwtInterceptor;

    @Test
    void listReturnsTheTree() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        SpeciesDTO dto = new SpeciesDTO(1L, null, null, "Halfling", null, List.of(), null, List.of(), false,
                List.of(), List.of());
        doReturn(ResponseEntity.ok(List.of(dto))).when(speciesService).listTree(eq(1L), eq(99L));

        mockMvc.perform(get("/api/1/species").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Halfling"))
                .andExpect(jsonPath("$[0].leaf").value(false));
    }

    @Test
    void createPassesTheBody() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.CREATED).build())
                .when(speciesService).createSpecies(eq(1L), eq(99L), any());

        mockMvc.perform(post("/api/1/species").requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Lightfoot\",\"parentId\":4,\"sizes\":[\"SMALL\"]}"))
                .andExpect(status().isCreated());

        verify(speciesService).createSpecies(eq(1L), eq(99L), argThat(r ->
                r.getName().equals("Lightfoot") && r.getParentId() == 4L
                        && r.getSizes().equals(List.of(SizeEnum.SMALL))));
    }

    @Test
    void featureEffectRoutesPassThePathSegments() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok().build()).when(speciesService)
                .removeEffect(eq(1L), eq(99L), eq(2L), eq(3L), eq(4L), eq("CONDITION"), eq(5L));

        mockMvc.perform(delete("/api/1/species/2/features/3/passives/4/effects/CONDITION/5").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk());
    }
}
