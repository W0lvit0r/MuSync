package org.wolvitor.Spells.controller;

import org.wolvitor.common.auth.AuthContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.wolvitor.Spells.services.SpellListManagementService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.Spells.SpellListDTO;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SpellListController.class)
class SpellListControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SpellListManagementService spellListManagementService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    private SpellListDTO listDto() {
        return new SpellListDTO(10L, 1L, "Standard Wizard List", List.of(), List.of());
    }

    @Test
    void listSpellListsReturnsThem() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(List.of(listDto())))
                .when(spellListManagementService).listSpellLists(eq(1L), eq(99L));

        mockMvc.perform(get("/api/1/spelllists").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Standard Wizard List"));
    }

    @Test
    void createSpellListReturnsCreated() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(201).body(listDto()))
                .when(spellListManagementService).createSpellList(eq(1L), eq(99L), any());

        mockMvc.perform(post("/api/1/spelllists")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType("application/json")
                        .content("{\"name\":\"Standard Wizard List\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void setClassesReturnsUpdatedList() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(listDto()))
                .when(spellListManagementService).setClasses(eq(1L), eq(99L), eq(10L),
                        argThat(request -> List.of(3L, 7L).equals(request.getClassIds())));

        mockMvc.perform(put("/api/1/spelllists/10/classes")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType("application/json")
                        .content("{\"classIds\":[3,7]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10));
    }

    @Test
    void setSpellsReturnsUpdatedList() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(listDto()))
                .when(spellListManagementService).setSpells(eq(1L), eq(99L), eq(10L), any());

        mockMvc.perform(put("/api/1/spelllists/10/spells")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType("application/json")
                        .content("{\"spellIds\":[4]}"))
                .andExpect(status().isOk());
    }

    @Test
    void deleteSpellListReturnsOk() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok().build()).when(spellListManagementService).deleteSpellList(eq(1L), eq(99L), eq(10L));

        mockMvc.perform(delete("/api/1/spelllists/10").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk());
    }
}
