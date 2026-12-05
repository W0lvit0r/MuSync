package org.wolvitor.CharacterSheet.controller;

import org.wolvitor.common.auth.AuthContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.wolvitor.CharacterSheet.services.CharacterCatalogService;
import org.wolvitor.CharacterSheet.services.CharacterEditorService;
import org.wolvitor.dtos.CharacterSheet.CharacterDTO;
import org.springframework.http.MediaType;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.CharacterSheet.CatalogClassDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterCatalogDTO;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CharacterEditorController.class)
class CharacterEditorControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CharacterCatalogService characterCatalogService;

    @MockitoBean
    private CharacterEditorService characterEditorService;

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

        mockMvc.perform(get("/api/4/character-catalog").requestAttr(AuthContext.CURRENT_USER_ID, 9L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.classes[0].name").value("Fighter"));
    }

    @Test
    void catalogSpellsPassesIdsThroughAndReturnsBody() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        org.wolvitor.dtos.CharacterSheet.CatalogSpellDTO fireBolt = new org.wolvitor.dtos.CharacterSheet.CatalogSpellDTO();
        fireBolt.setName("Fire Bolt");
        fireBolt.setClassIds(List.of(3L));
        doReturn(ResponseEntity.ok(List.of(fireBolt))).when(characterCatalogService).spells(4L, 9L);

        mockMvc.perform(get("/api/4/character-catalog/spells").requestAttr(AuthContext.CURRENT_USER_ID, 9L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Fire Bolt"))
                .andExpect(jsonPath("$[0].classIds[0]").value(3));
    }

    @Test
    void catalogSpellDetailPassesIdsThroughAndReturnsBody() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        org.wolvitor.dtos.Spells.SpellDTO fireBolt = new org.wolvitor.dtos.Spells.SpellDTO();
        fireBolt.setName("Fire Bolt");
        doReturn(ResponseEntity.ok(fireBolt)).when(characterCatalogService).spell(4L, 9L, 12L);

        mockMvc.perform(get("/api/4/character-catalog/spells/12").requestAttr(AuthContext.CURRENT_USER_ID, 9L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Fire Bolt"));
    }

    @Test
    void catalogReturnsForbiddenFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(403).body(Map.of("message", "nope")))
                .when(characterCatalogService).catalog(4L, 9L);

        mockMvc.perform(get("/api/4/character-catalog").requestAttr(AuthContext.CURRENT_USER_ID, 9L))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("nope"));
    }

    @Test
    void createPassesBodyThroughAndReturns201() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        CharacterDTO created = new CharacterDTO();
        created.setId(77L);
        created.setName("Thorin");
        doReturn(ResponseEntity.status(201).body(created)).when(characterEditorService)
                .create(org.mockito.ArgumentMatchers.eq(4L), org.mockito.ArgumentMatchers.eq(9L),
                        org.mockito.ArgumentMatchers.argThat(d -> d != null && "Thorin".equals(d.getName())
                                && d.getClasses().size() == 1 && d.getClasses().get(0).getClassId() == 5L
                                && d.getAbilities().get(org.wolvitor.enums.Ability.STR) == 15));

        mockMvc.perform(post("/api/4/characters/native").requestAttr(AuthContext.CURRENT_USER_ID, 9L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Thorin\",\"speciesId\":3,\"abilities\":{\"STR\":15},"
                                + "\"classes\":[{\"classId\":5,\"level\":2}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(77))
                .andExpect(jsonPath("$.name").value("Thorin"));
    }

    @Test
    void createReturnsFieldErrorsFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.badRequest().body(Map.of("message", "The character has 1 problem(s).")))
                .when(characterEditorService).create(any(), any(), any());

        mockMvc.perform(post("/api/4/characters/native").requestAttr(AuthContext.CURRENT_USER_ID, 9L)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void editorLoadPassesIdsThrough() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        org.wolvitor.dtos.CharacterSheet.CharacterEditorDTO dto = new org.wolvitor.dtos.CharacterSheet.CharacterEditorDTO();
        dto.setId(12L);
        dto.setName("Thorin");
        dto.setAdjustments(List.of(new org.wolvitor.dtos.CharacterSheet.ImportAdjustmentRowDTO("VALUE", 3L, "ARMOR_CLASS", 11)));
        doReturn(ResponseEntity.ok(dto)).when(characterEditorService).getForEdit(4L, 9L, 12L);

        mockMvc.perform(get("/api/4/characters/12/editor").requestAttr(AuthContext.CURRENT_USER_ID, 9L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Thorin"))
                .andExpect(jsonPath("$.adjustments[0].kind").value("VALUE"))
                .andExpect(jsonPath("$.adjustments[0].target").value("ARMOR_CLASS"))
                .andExpect(jsonPath("$.adjustments[0].value").value(11));
    }

    @Test
    void updatePassesBodyThrough() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        CharacterDTO updated = new CharacterDTO();
        updated.setId(12L);
        doReturn(ResponseEntity.ok(updated)).when(characterEditorService)
                .update(org.mockito.ArgumentMatchers.eq(4L), org.mockito.ArgumentMatchers.eq(9L),
                        org.mockito.ArgumentMatchers.eq(12L),
                        org.mockito.ArgumentMatchers.argThat(d -> d != null && "Thorin".equals(d.getName())));

        mockMvc.perform(put("/api/4/characters/12").requestAttr(AuthContext.CURRENT_USER_ID, 9L)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Thorin\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(12));
    }

    @Test
    void updateReturnsForbiddenFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(403).body(Map.of("message", "nope")))
                .when(characterEditorService).update(any(), any(), any(), any());

        mockMvc.perform(put("/api/4/characters/12").requestAttr(AuthContext.CURRENT_USER_ID, 9L)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void catalogCarriesSkills() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        CharacterCatalogDTO dto = new CharacterCatalogDTO();
        dto.setClasses(List.of());
        dto.setSpecies(List.of());
        dto.setSkills(List.of(new org.wolvitor.dtos.CharacterSheet.CatalogSkillDTO(7L, "Athletics")));
        doReturn(ResponseEntity.ok(dto)).when(characterCatalogService).catalog(4L, 9L);

        mockMvc.perform(get("/api/4/character-catalog").requestAttr(AuthContext.CURRENT_USER_ID, 9L))
                .andExpect(jsonPath("$.skills[0].id").value(7))
                .andExpect(jsonPath("$.skills[0].name").value("Athletics"));
    }

    @Test
    void editorLoadCarriesPicksAndProficientSkills() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        org.wolvitor.dtos.CharacterSheet.CharacterEditorDTO dto = new org.wolvitor.dtos.CharacterSheet.CharacterEditorDTO();
        org.wolvitor.dtos.CharacterSheet.PickDraftDTO pick = new org.wolvitor.dtos.CharacterSheet.PickDraftDTO();
        pick.setFeatureId(21L);
        pick.setOptionIds(List.of(22L));
        pick.setValues(List.of("LUTE"));
        pick.setSkillIds(List.of(7L));
        dto.setPicks(List.of(pick));
        dto.setProficientSkillIds(List.of(7L, 9L));
        doReturn(ResponseEntity.ok(dto)).when(characterEditorService).getForEdit(4L, 9L, 12L);

        mockMvc.perform(get("/api/4/characters/12/editor").requestAttr(AuthContext.CURRENT_USER_ID, 9L))
                .andExpect(jsonPath("$.picks[0].featureId").value(21))
                .andExpect(jsonPath("$.picks[0].optionIds[0]").value(22))
                .andExpect(jsonPath("$.picks[0].values[0]").value("LUTE"))
                .andExpect(jsonPath("$.picks[0].skillIds[0]").value(7))
                .andExpect(jsonPath("$.proficientSkillIds[1]").value(9));
    }

    @Test
    void updateReadsPicksFromTheBody() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(new CharacterDTO())).when(characterEditorService)
                .update(org.mockito.ArgumentMatchers.eq(4L), org.mockito.ArgumentMatchers.eq(9L),
                        org.mockito.ArgumentMatchers.eq(12L),
                        org.mockito.ArgumentMatchers.argThat(d -> d != null && d.getPicks() != null
                                && d.getPicks().size() == 1 && d.getPicks().get(0).getFeatureId() == 21L
                                && d.getPicks().get(0).getOptionIds().equals(List.of(22L))));

        mockMvc.perform(put("/api/4/characters/12").requestAttr(AuthContext.CURRENT_USER_ID, 9L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"picks\":[{\"featureId\":21,\"optionIds\":[22]}]}"))
                .andExpect(status().isOk());
    }

    @Test
    void updateReadsFeatsFromTheBody() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(new CharacterDTO())).when(characterEditorService)
                .update(org.mockito.ArgumentMatchers.eq(4L), org.mockito.ArgumentMatchers.eq(9L),
                        org.mockito.ArgumentMatchers.eq(12L),
                        org.mockito.ArgumentMatchers.argThat(d -> d != null && d.getFeats() != null
                                && d.getFeats().size() == 1 && d.getFeats().get(0).getId() == 3L
                                && d.getFeats().get(0).getFeatId() == 5L
                                && d.getFeats().get(0).getChoiceFeatureId() == 6L
                                && d.getFeats().get(0).getPicks().get(0).getAbilities().equals(List.of("CON"))));

        mockMvc.perform(put("/api/4/characters/12").requestAttr(AuthContext.CURRENT_USER_ID, 9L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feats\":[{\"id\":3,\"featId\":5,\"choiceFeatureId\":6,"
                                + "\"picks\":[{\"featureId\":7,\"abilities\":[\"CON\"]}]}]}"))
                .andExpect(status().isOk());
    }

    @Test
    void editorLoadCarriesFeatsProficienciesAndSpellcasting() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        org.wolvitor.dtos.CharacterSheet.CharacterEditorDTO dto = new org.wolvitor.dtos.CharacterSheet.CharacterEditorDTO();
        org.wolvitor.dtos.CharacterSheet.EditorFeatDTO feat = new org.wolvitor.dtos.CharacterSheet.EditorFeatDTO();
        feat.setId(3L);
        feat.setFeatId(5L);
        feat.setFeatName("Resilient");
        feat.setChoiceFeatureId(6L);
        feat.setUnmetPrerequisites(List.of("STR 13+"));
        dto.setFeats(List.of(feat));
        dto.setStoredProficiencies(new org.wolvitor.dtos.CharacterSheet.StoredProficienciesDTO(
                List.of("SHIELDS"), List.of(), List.of("SMITHS_TOOLS")));
        dto.setImportedSpellcasting(true);
        doReturn(ResponseEntity.ok(dto)).when(characterEditorService).getForEdit(4L, 9L, 12L);

        mockMvc.perform(get("/api/4/characters/12/editor").requestAttr(AuthContext.CURRENT_USER_ID, 9L))
                .andExpect(jsonPath("$.feats[0].id").value(3))
                .andExpect(jsonPath("$.feats[0].featId").value(5))
                .andExpect(jsonPath("$.feats[0].featName").value("Resilient"))
                .andExpect(jsonPath("$.feats[0].choiceFeatureId").value(6))
                .andExpect(jsonPath("$.feats[0].picks").isArray())
                .andExpect(jsonPath("$.feats[0].unmetPrerequisites[0]").value("STR 13+"))
                .andExpect(jsonPath("$.storedProficiencies.armor[0]").value("SHIELDS"))
                .andExpect(jsonPath("$.storedProficiencies.tools[0]").value("SMITHS_TOOLS"))
                .andExpect(jsonPath("$.importedSpellcasting").value(true));
    }

    @Test
    void catalogCarriesFeatsAndSpellcasterFlags() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        org.wolvitor.dtos.CharacterSheet.CatalogFeatDTO feat = new org.wolvitor.dtos.CharacterSheet.CatalogFeatDTO();
        feat.setId(5L);
        feat.setName("Resilient");
        feat.setRepeatable(false);
        CatalogClassDTO wizard = new CatalogClassDTO();
        wizard.setName("Wizard");
        wizard.setSpellcaster(true);
        CharacterCatalogDTO dto = new CharacterCatalogDTO();
        dto.setClasses(List.of(wizard));
        dto.setSpecies(List.of());
        dto.setFeats(List.of(feat));
        doReturn(ResponseEntity.ok(dto)).when(characterCatalogService).catalog(4L, 9L);

        mockMvc.perform(get("/api/4/character-catalog").requestAttr(AuthContext.CURRENT_USER_ID, 9L))
                .andExpect(jsonPath("$.feats[0].id").value(5))
                .andExpect(jsonPath("$.feats[0].name").value("Resilient"))
                .andExpect(jsonPath("$.feats[0].repeatable").value(false))
                .andExpect(jsonPath("$.feats[0].prerequisites").isArray())
                .andExpect(jsonPath("$.classes[0].spellcaster").value(true));
    }

    @Test
    void deleteAdjustmentPassesKindAndIdThrough() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(new org.wolvitor.dtos.CharacterSheet.CharacterEditorDTO()))
                .when(characterEditorService).deleteAdjustment(4L, 9L, 12L, "SKILL", 33L);

        mockMvc.perform(delete("/api/4/characters/12/adjustments/SKILL/33").requestAttr(AuthContext.CURRENT_USER_ID, 9L))
                .andExpect(status().isOk());
    }

    @Test
    void deleteAdjustmentReturns404FromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.notFound().build())
                .when(characterEditorService).deleteAdjustment(any(), any(), any(), any(), any());

        mockMvc.perform(delete("/api/4/characters/12/adjustments/VALUE/1").requestAttr(AuthContext.CURRENT_USER_ID, 9L))
                .andExpect(status().isNotFound());
    }
}
