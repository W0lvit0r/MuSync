package org.wolvitor.Classes.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.wolvitor.Classes.services.ClassManagementService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.Classes.ClassDTO;
import org.wolvitor.dtos.Classes.FeatureDTO;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ClassController.class)
class ClassControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ClassManagementService classManagementService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    @Test
    void listClassesReturnsThem() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(List.of(new ClassDTO(1L, 1L, "Barbarian", List.of()))))
                .when(classManagementService).listClasses(eq(1L), eq(99L));

        mockMvc.perform(get("/api/1/classes").param("userId", "99"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Barbarian"));
    }

    @Test
    void listClassesReturnsForbiddenFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "nope")))
                .when(classManagementService).listClasses(eq(1L), eq(5L));

        mockMvc.perform(get("/api/1/classes").param("userId", "5"))
                .andExpect(status().isForbidden());
    }

    @Test
    void createClassPostsAndReturnsCreated() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.CREATED).body(new ClassDTO(1L, 1L, "Barbarian", List.of())))
                .when(classManagementService).createClass(eq(1L), eq(99L), any());

        mockMvc.perform(post("/api/1/classes")
                        .param("userId", "99")
                        .contentType("application/json")
                        .content("{\"name\":\"Barbarian\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Barbarian"));
    }

    @Test
    void deleteClassReturnsOk() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok().build()).when(classManagementService).deleteClass(eq(1L), eq(99L), eq(5L));

        mockMvc.perform(delete("/api/1/classes/5").param("userId", "99"))
                .andExpect(status().isOk());
    }

    @Test
    void getClassReturnsIt() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(new ClassDTO(5L, 1L, "Barbarian", List.of())))
                .when(classManagementService).getClass(eq(1L), eq(99L), eq(5L));

        mockMvc.perform(get("/api/1/classes/5").param("userId", "99"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Barbarian"));
    }

    @Test
    void renameClassPutsAndReturnsUpdated() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(new ClassDTO(5L, 1L, "Berserker", List.of())))
                .when(classManagementService).renameClass(eq(1L), eq(99L), eq(5L), any());

        mockMvc.perform(put("/api/1/classes/5")
                        .param("userId", "99")
                        .contentType("application/json")
                        .content("{\"name\":\"Berserker\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Berserker"));
    }

    @Test
    void addFeaturePostsAndReturnsCreated() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        FeatureDTO featureDTO = new FeatureDTO(20L, 1, "Rage", 2, null, List.of(), List.of());
        featureDTO.setName("Rage");
        doReturn(ResponseEntity.status(HttpStatus.CREATED)
                .body(new ClassDTO(5L, 1L, "Barbarian", List.of(featureDTO))))
                .when(classManagementService).addFeature(eq(1L), eq(99L), eq(5L), any());

        mockMvc.perform(post("/api/1/classes/5/features")
                        .param("userId", "99")
                        .contentType("application/json")
                        .content("{\"level\":1,\"name\":\"Rage\",\"description\":\"Rage\",\"maxUses\":2,\"regainAt\":\"LONG_REST\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.features[0].description").value("Rage"))
                .andExpect(jsonPath("$.features[0].name").value("Rage"));
    }

    @Test
    void editFeaturePutsAndReturnsUpdated() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(new ClassDTO(5L, 1L, "Barbarian", List.of())))
                .when(classManagementService).editFeature(eq(1L), eq(99L), eq(5L), eq(20L), any());

        mockMvc.perform(put("/api/1/classes/5/features/20")
                        .param("userId", "99")
                        .contentType("application/json")
                        .content("{\"level\":2,\"description\":\"Rage (updated)\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void removeFeatureReturnsOk() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(new ClassDTO(5L, 1L, "Barbarian", List.of())))
                .when(classManagementService).removeFeature(eq(1L), eq(99L), eq(5L), eq(20L));

        mockMvc.perform(delete("/api/1/classes/5/features/20").param("userId", "99"))
                .andExpect(status().isOk());
    }

    @Test
    void addActionPostsAndReturnsCreated() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.CREATED).body(new ClassDTO(5L, 1L, "Barbarian", List.of())))
                .when(classManagementService).addAction(eq(1L), eq(99L), eq(5L), eq(20L), any());

        mockMvc.perform(post("/api/1/classes/5/features/20/actions")
                        .param("userId", "99")
                        .contentType("application/json")
                        .content("{\"actionType\":\"BONUS_ACTION\",\"isAttack\":false,\"name\":\"Rage\",\"description\":\"Rage\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void editActionPutsAndReturnsUpdated() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(new ClassDTO(5L, 1L, "Barbarian", List.of())))
                .when(classManagementService).editAction(eq(1L), eq(99L), eq(5L), eq(20L), eq(30L), any());

        mockMvc.perform(put("/api/1/classes/5/features/20/actions/30")
                        .param("userId", "99")
                        .contentType("application/json")
                        .content("{\"actionType\":\"BONUS_ACTION\",\"isAttack\":false,\"name\":\"Rage\",\"description\":\"Rage\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void removeActionReturnsOk() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(new ClassDTO(5L, 1L, "Barbarian", List.of())))
                .when(classManagementService).removeAction(eq(1L), eq(99L), eq(5L), eq(20L), eq(30L));

        mockMvc.perform(delete("/api/1/classes/5/features/20/actions/30").param("userId", "99"))
                .andExpect(status().isOk());
    }

    @Test
    void addPassivePostsAndReturnsCreated() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.CREATED).body(new ClassDTO(5L, 1L, "Barbarian", List.of())))
                .when(classManagementService).addPassive(eq(1L), eq(99L), eq(5L), eq(20L), any());

        mockMvc.perform(post("/api/1/classes/5/features/20/passives")
                        .param("userId", "99")
                        .contentType("application/json")
                        .content("{\"name\":\"Unarmored Defense\",\"description\":\"AC bonus\",\"effects\":[]}"))
                .andExpect(status().isCreated());
    }

    @Test
    void editPassivePutsAndReturnsUpdated() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(new ClassDTO(5L, 1L, "Barbarian", List.of())))
                .when(classManagementService).editPassive(eq(1L), eq(99L), eq(5L), eq(20L), eq(30L), any());

        mockMvc.perform(put("/api/1/classes/5/features/20/passives/30")
                        .param("userId", "99")
                        .contentType("application/json")
                        .content("{\"name\":\"Unarmored Defense\",\"description\":\"AC bonus\",\"effects\":[]}"))
                .andExpect(status().isOk());
    }

    @Test
    void removePassiveReturnsOk() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(new ClassDTO(5L, 1L, "Barbarian", List.of())))
                .when(classManagementService).removePassive(eq(1L), eq(99L), eq(5L), eq(20L), eq(30L));

        mockMvc.perform(delete("/api/1/classes/5/features/20/passives/30").param("userId", "99"))
                .andExpect(status().isOk());
    }

    @Test
    void addEffectPostsAndReturnsCreated() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.CREATED).body(new ClassDTO(5L, 1L, "Barbarian", List.of())))
                .when(classManagementService).addEffect(eq(1L), eq(99L), eq(5L), eq(20L), eq(30L), any());

        mockMvc.perform(post("/api/1/classes/5/features/20/passives/30/effects")
                        .param("userId", "99")
                        .contentType("application/json")
                        .content("{\"effectType\":\"CONDITION\",\"condition\":\"POISONED\",\"mode\":\"IMMUNE\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void editEffectPutsAndReturnsUpdated() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(new ClassDTO(5L, 1L, "Barbarian", List.of())))
                .when(classManagementService).editEffect(eq(1L), eq(99L), eq(5L), eq(20L), eq(30L), eq("CONDITION"), eq(40L), any());

        mockMvc.perform(put("/api/1/classes/5/features/20/passives/30/effects/CONDITION/40")
                        .param("userId", "99")
                        .contentType("application/json")
                        .content("{\"effectType\":\"CONDITION\",\"condition\":\"POISONED\",\"mode\":\"IMMUNE\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void removeEffectReturnsOk() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(new ClassDTO(5L, 1L, "Barbarian", List.of())))
                .when(classManagementService).removeEffect(eq(1L), eq(99L), eq(5L), eq(20L), eq(30L), eq("CONDITION"), eq(40L));

        mockMvc.perform(delete("/api/1/classes/5/features/20/passives/30/effects/CONDITION/40").param("userId", "99"))
                .andExpect(status().isOk());
    }
}
