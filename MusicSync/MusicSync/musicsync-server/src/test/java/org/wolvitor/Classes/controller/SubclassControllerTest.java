package org.wolvitor.Classes.controller;

import org.wolvitor.common.auth.AuthContext;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.wolvitor.Classes.services.SubclassService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.Classes.ConditionEffectRequestDTO;
import org.wolvitor.dtos.Classes.EffectRequestDTO;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Classes.SubclassDTO;
import org.wolvitor.enums.Conditions;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.dtos.Classes.SubclassGroupDTO;
import org.wolvitor.dtos.Classes.SubclassRequestDTO;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SubclassController.class)
class SubclassControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SubclassService subclassService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    @Test
    void listGroupsReturnsThem() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        SubclassGroupDTO group = new SubclassGroupDTO(1L, "Cleric", null, "Divine Domain", 1, List.of());
        doReturn(ResponseEntity.ok(List.of(group))).when(subclassService).listGroups(eq(1L), eq(99L));

        mockMvc.perform(get("/api/1/subclasses").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].className").value("Cleric"));

        verify(subclassService).listGroups(1L, 99L);
    }

    @Test
    void listGroupsReturnsForbiddenFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "nope")))
                .when(subclassService).listGroups(eq(1L), eq(5L));

        mockMvc.perform(get("/api/1/subclasses").requestAttr(AuthContext.CURRENT_USER_ID, 5L))
                .andExpect(status().isForbidden());
    }

    @Test
    void getSubclassReturnsIt() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        SubclassDTO dto = new SubclassDTO(7L, 1L, "Cleric", 1L, "Life Domain", false, List.of());
        doReturn(ResponseEntity.ok(dto)).when(subclassService).getSubclass(eq(1L), eq(99L), eq(7L));

        mockMvc.perform(get("/api/1/subclasses/7").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Life Domain"));

        verify(subclassService).getSubclass(1L, 99L, 7L);
    }

    @Test
    void getSubclassReturnsNotFoundFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.notFound().build()).when(subclassService).getSubclass(eq(1L), eq(99L), eq(7L));

        mockMvc.perform(get("/api/1/subclasses/7").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isNotFound());
    }

    @Test
    void createSubclassPostsAndReturnsCreated() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        SubclassDTO dto = new SubclassDTO(7L, 1L, "Cleric", 1L, "Life Domain", false, List.of());
        doReturn(ResponseEntity.status(HttpStatus.CREATED).body(dto))
                .when(subclassService).createSubclass(eq(1L), eq(99L), any());

        mockMvc.perform(post("/api/1/subclasses")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType("application/json")
                        .content("{\"classId\":1,\"name\":\"Life Domain\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Life Domain"));

        ArgumentCaptor<SubclassRequestDTO> captor = ArgumentCaptor.forClass(SubclassRequestDTO.class);
        verify(subclassService).createSubclass(eq(1L), eq(99L), captor.capture());
        assertThat(captor.getValue().getClassId()).isEqualTo(1L);
        assertThat(captor.getValue().getName()).isEqualTo("Life Domain");
    }

    @Test
    void renameSubclassPutsAndReturnsUpdated() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        SubclassDTO dto = new SubclassDTO(7L, 1L, "Cleric", 1L, "Life Domain Renamed", false, List.of());
        doReturn(ResponseEntity.ok(dto))
                .when(subclassService).renameSubclass(eq(1L), eq(99L), eq(7L), any());

        mockMvc.perform(put("/api/1/subclasses/7")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType("application/json")
                        .content("{\"name\":\"Life Domain Renamed\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Life Domain Renamed"));

        ArgumentCaptor<SubclassRequestDTO> captor = ArgumentCaptor.forClass(SubclassRequestDTO.class);
        verify(subclassService).renameSubclass(eq(1L), eq(99L), eq(7L), captor.capture());
        assertThat(captor.getValue().getName()).isEqualTo("Life Domain Renamed");
    }

    @Test
    void deleteSubclassReturnsOk() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok().build()).when(subclassService).deleteSubclass(eq(1L), eq(99L), eq(7L));

        mockMvc.perform(delete("/api/1/subclasses/7").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk());

        verify(subclassService).deleteSubclass(1L, 99L, 7L);
    }

    @Test
    void deleteSubclassReturnsConflictFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "in use")))
                .when(subclassService).deleteSubclass(eq(1L), eq(99L), eq(7L));

        mockMvc.perform(delete("/api/1/subclasses/7").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isConflict());
    }

    @Test
    void clearCasterProgressionDeletesAndReturnsUpdated() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        SubclassDTO dto = new SubclassDTO(7L, 1L, "Cleric", 1L, "Life Domain", false, List.of());
        doReturn(ResponseEntity.ok(dto))
                .when(subclassService).clearCasterProgression(eq(1L), eq(99L), eq(7L));

        mockMvc.perform(delete("/api/1/subclasses/7/caster-progression").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Life Domain"));

        verify(subclassService).clearCasterProgression(1L, 99L, 7L);
    }

    @Test
    void clearCasterProgressionReturnsNotFoundFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.notFound().build()).when(subclassService).clearCasterProgression(eq(1L), eq(99L), eq(7L));

        mockMvc.perform(delete("/api/1/subclasses/7/caster-progression").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isNotFound());
    }

    @Test
    void clearCasterProgressionReturnsForbiddenFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "only the campaign's DM can access DM-Space")))
                .when(subclassService).clearCasterProgression(eq(1L), eq(5L), eq(7L));

        mockMvc.perform(delete("/api/1/subclasses/7/caster-progression").requestAttr(AuthContext.CURRENT_USER_ID, 5L))
                .andExpect(status().isForbidden());
    }

    // --- feature-tree routes (Task 5) ---

    @Test
    void addFeaturePostsToTheSubclassAndDelegatesTheRequest() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        SubclassDTO dto = new SubclassDTO(7L, 1L, "Cleric", 1L, "Life Domain", false, List.of());
        doReturn(ResponseEntity.status(HttpStatus.CREATED).body(dto))
                .when(subclassService).addFeature(eq(1L), eq(99L), eq(7L), any());

        mockMvc.perform(post("/api/1/subclasses/7/features")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType("application/json")
                        .content("{\"level\":3,\"name\":\"Disciple of Life\",\"description\":\"Heal more\",\"kind\":\"GRANTED\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Life Domain"));

        ArgumentCaptor<FeatureRequestDTO> captor = ArgumentCaptor.forClass(FeatureRequestDTO.class);
        verify(subclassService).addFeature(eq(1L), eq(99L), eq(7L), captor.capture());
        assertThat(captor.getValue().getLevel()).isEqualTo(3);
        assertThat(captor.getValue().getName()).isEqualTo("Disciple of Life");
        assertThat(captor.getValue().getKind()).isEqualTo(FeatureKind.GRANTED);
    }

    @Test
    void editEffectPutsToTheSubclassAndDelegatesEveryPathVariable() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        SubclassDTO dto = new SubclassDTO(7L, 1L, "Cleric", 1L, "Life Domain", false, List.of());
        doReturn(ResponseEntity.ok(dto))
                .when(subclassService).editEffect(eq(1L), eq(99L), eq(7L), eq(20L), eq(30L), eq("CONDITION"), eq(40L), any());

        mockMvc.perform(put("/api/1/subclasses/7/features/20/passives/30/effects/CONDITION/40")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType("application/json")
                        .content("{\"effectType\":\"CONDITION\",\"condition\":\"POISONED\",\"mode\":\"IMMUNE\"}"))
                .andExpect(status().isOk());

        ArgumentCaptor<EffectRequestDTO> captor = ArgumentCaptor.forClass(EffectRequestDTO.class);
        verify(subclassService).editEffect(eq(1L), eq(99L), eq(7L), eq(20L), eq(30L), eq("CONDITION"), eq(40L),
                captor.capture());
        assertThat(captor.getValue()).isInstanceOf(ConditionEffectRequestDTO.class);
        assertThat(((ConditionEffectRequestDTO) captor.getValue()).getCondition()).isEqualTo(Conditions.POISONED);
    }
}
