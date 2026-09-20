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
import org.wolvitor.dtos.PageDTO;
import org.wolvitor.dtos.Spells.SpellDTO;
import org.wolvitor.dtos.Spells.SpellSummaryDTO;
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
        SpellDTO dto = new SpellDTO();
        dto.setId(5L);
        dto.setCampaignId(1L);
        dto.setName("Fireball");
        dto.setLevel(3);
        dto.setSchool(SpellSchool.EVOCATION);
        dto.setCastingTime(CastingTime.ACTION);
        dto.setCastingTimeAmount(1);
        dto.setRangeType(RangeType.RANGED);
        dto.setRangeFeet(150);
        dto.setAreaOfEffectShape(AreaOfEffectShape.SPHERE);
        dto.setAreaOfEffectSize(20);
        dto.setAreaOfEffectSize2(null);
        dto.setVerbalComponent(true);
        dto.setSomaticComponent(true);
        dto.setMaterialComponent(true);
        dto.setMaterialDescription("A tiny ball of bat guano and sulfur.");
        dto.setConcentration(false);
        dto.setRitual(false);
        dto.setDuration(0);
        dto.setDurationUnit(DurationUnit.INSTANTANEOUS);
        dto.setDescription("A bright streak...");
        dto.setHigherLevelDescription("");
        return dto;
    }

    @Test
    void searchSpellsUsesDefaultPagingAndReturnsPage() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(new PageDTO<>(List.of(fireballDto()), 0, 20, 1, 1)))
                .when(spellManagementService)
                .searchSpells(eq(1L), eq(99L), isNull(), isNull(), isNull(), eq(0), eq(20));

        mockMvc.perform(get("/api/1/spells").param("userId", "99"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Fireball"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    @Test
    void searchSpellsPassesFiltersAndPaging() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(new PageDTO<>(List.of(), 2, 10, 25, 3)))
                .when(spellManagementService)
                .searchSpells(eq(1L), eq(99L), eq("fire"), eq(3), eq(SpellSchool.EVOCATION), eq(2), eq(10));

        mockMvc.perform(get("/api/1/spells")
                        .param("userId", "99")
                        .param("name", "fire")
                        .param("level", "3")
                        .param("school", "EVOCATION")
                        .param("page", "2")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(2))
                .andExpect(jsonPath("$.totalPages").value(3));
    }

    @Test
    void searchSpellsBadPagingFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.badRequest().body(Map.of("message", "page must be 0 or greater")))
                .when(spellManagementService)
                .searchSpells(eq(1L), eq(99L), isNull(), isNull(), isNull(), eq(-1), eq(20));

        mockMvc.perform(get("/api/1/spells").param("userId", "99").param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("page must be 0 or greater"));
    }

    @Test
    void getSpellSummariesReturnsThem() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(List.of(new SpellSummaryDTO(5L, null, "Fireball", 3))))
                .when(spellManagementService).getSpellSummaries(eq(1L), eq(99L));

        mockMvc.perform(get("/api/1/spells/summary").param("userId", "99"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(5))
                .andExpect(jsonPath("$[0].campaignId").isEmpty())
                .andExpect(jsonPath("$[0].name").value("Fireball"))
                .andExpect(jsonPath("$[0].level").value(3));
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
