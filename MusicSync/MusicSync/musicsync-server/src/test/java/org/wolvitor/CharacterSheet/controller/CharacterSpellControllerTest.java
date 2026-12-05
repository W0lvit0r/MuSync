package org.wolvitor.CharacterSheet.controller;

import org.wolvitor.common.auth.AuthContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.wolvitor.CharacterSheet.services.CharacterSpellService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.CharacterSheet.CharacterSpellDTO;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CharacterSpellController.class)
class CharacterSpellControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CharacterSpellService characterSpellService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    @Test
    void listCharacterSpellsReturnsThem() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(List.of(new CharacterSpellDTO(10L, 2L, "Fire Bolt", true, true))))
                .when(characterSpellService).listCharacterSpells(eq(1L), eq(1L), eq(99L));

        mockMvc.perform(get("/api/1/characters/1/spells").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].spellName").value("Fire Bolt"));
    }

    @Test
    void addCharacterSpellReturnsCreated() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(201).body(new CharacterSpellDTO(10L, 2L, "Fire Bolt", true, true)))
                .when(characterSpellService).addCharacterSpell(eq(1L), eq(1L), eq(99L), any());

        mockMvc.perform(post("/api/1/characters/1/spells")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType("application/json")
                        .content("{\"spellId\":2,\"known\":true,\"prepared\":true}"))
                .andExpect(status().isCreated());
    }

    @Test
    void updateCharacterSpellReturnsOk() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(new CharacterSpellDTO(10L, 2L, "Fire Bolt", true, false)))
                .when(characterSpellService).updateCharacterSpell(eq(1L), eq(1L), eq(2L), eq(99L), any());

        mockMvc.perform(patch("/api/1/characters/1/spells/2")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType("application/json")
                        .content("{\"prepared\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.prepared").value(false));
    }

    @Test
    void prepareCharacterSpellReturnsCreatedAndPassesTheDeserializedClassId() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(201).body(new CharacterSpellDTO(10L, 2L, "Fire Bolt", true, true)))
                .when(characterSpellService).prepareCharacterSpell(eq(1L), eq(1L), eq(2L), eq(99L), eq(30L));

        mockMvc.perform(put("/api/1/characters/1/spells/2")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType("application/json")
                        .content("{\"classId\":30}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.spellName").value("Fire Bolt"));

        verify(characterSpellService).prepareCharacterSpell(1L, 1L, 2L, 99L, 30L);
    }

    @Test
    void removeCharacterSpellReturnsOk() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok().build())
                .when(characterSpellService).removeCharacterSpell(eq(1L), eq(1L), eq(2L), eq(99L), isNull());

        mockMvc.perform(delete("/api/1/characters/1/spells/2").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk());
    }

    @Test
    void removeCharacterSpellPassesTheClassIdQueryParam() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok().build())
                .when(characterSpellService).removeCharacterSpell(eq(1L), eq(1L), eq(2L), eq(99L), eq(30L));

        mockMvc.perform(delete("/api/1/characters/1/spells/2")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .param("classId", "30"))
                .andExpect(status().isOk());

        verify(characterSpellService).removeCharacterSpell(1L, 1L, 2L, 99L, 30L);
    }
}
