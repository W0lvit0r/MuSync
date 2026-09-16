package org.wolvitor.Spells.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.wolvitor.Spells.services.SpellManagementService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.Spells.SpellDTO;
import org.wolvitor.enums.AreaOfEffectShape;
import org.wolvitor.enums.CastingTime;
import org.wolvitor.enums.DurationUnit;
import org.wolvitor.enums.RangeType;
import org.wolvitor.enums.SpellSchool;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SpellController.class)
class SpellControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SpellManagementService spellManagementService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    @MockitoBean
    private org.wolvitor.Spells.importer.Open5eSpellImportService open5eSpellImportService;

    private SpellDTO fireballDto() {
        return new SpellDTO(5L, 1L, "Fireball", 3, SpellSchool.EVOCATION, CastingTime.ACTION, 1,
                RangeType.RANGED, 150, AreaOfEffectShape.SPHERE, 20, null, true, true, true,
                "A tiny ball of bat guano and sulfur.", false, false, 0, DurationUnit.INSTANTANEOUS,
                "A bright streak...", "");
    }

    @Test
    void searchSpellsReturnsThem() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(List.of(fireballDto())))
                .when(spellManagementService).searchSpells(eq(1L), eq(99L), isNull(), isNull(), isNull(), eq(0), eq(20));

        mockMvc.perform(get("/api/1/spells").param("userId", "99"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Fireball"));
    }

    @Test
    void createSpellPostsAndReturnsCreated() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.CREATED).body(fireballDto()))
                .when(spellManagementService).createSpell(eq(1L), eq(99L), any());

        mockMvc.perform(post("/api/1/spells")
                        .param("userId", "99")
                        .contentType("application/json")
                        .content("{\"name\":\"Fireball\",\"level\":3,\"school\":\"EVOCATION\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Fireball"));
    }

    @Test
    void createSpellForbiddenFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "nope")))
                .when(spellManagementService).createSpell(eq(1L), eq(5L), any());

        mockMvc.perform(post("/api/1/spells")
                        .param("userId", "5")
                        .contentType("application/json")
                        .content("{\"name\":\"Fireball\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void deleteSpellReturnsOk() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok().build()).when(spellManagementService).deleteSpell(eq(1L), eq(99L), eq(5L));

        mockMvc.perform(delete("/api/1/spells/5").param("userId", "99"))
                .andExpect(status().isOk());
    }

    @Test
    void importSrdSpellsReturnsSummary() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(Map.of("imported", 319, "skipped", 0, "failed", 0, "total", 319)))
                .when(open5eSpellImportService).importSrdSpells();

        mockMvc.perform(post("/api/spells/import"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imported").value(319));
    }
}
