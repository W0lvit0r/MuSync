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
import org.wolvitor.Classes.services.ClassManagementService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.Classes.ClassCopyRequestDTO;
import org.wolvitor.dtos.Classes.ClassDTO;
import org.wolvitor.dtos.Classes.ClassReplacesRequestDTO;
import org.wolvitor.dtos.Classes.ClassSpellBudgetRowDTO;
import org.wolvitor.dtos.Classes.FeatureDTO;
import org.wolvitor.dtos.Classes.OptionRequestDTO;
import org.wolvitor.dtos.Classes.UpdateClassRequestDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.enums.FeatureKind;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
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

        mockMvc.perform(get("/api/1/classes").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Barbarian"));
    }

    // A global (SRD) class serialises with campaignId: null and its budget
    // rows on the wire (class-model-merge Task 3) -- read-only in DM Space,
    // but still visible in the class list.
    @Test
    void listClassesSerialisesAGlobalClassWithNullCampaignIdAndBudgets() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        ClassDTO global = new ClassDTO(1L, null, "Cleric", List.of());
        global.setBudgets(List.of(new ClassSpellBudgetRowDTO(1, 3, null)));
        doReturn(ResponseEntity.ok(List.of(global)))
                .when(classManagementService).listClasses(eq(1L), eq(99L));

        mockMvc.perform(get("/api/1/classes").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].campaignId").value(nullValue()))
                .andExpect(jsonPath("$[0].budgets[0].classLevel").value(1));
    }

    @Test
    void listClassesReturnsForbiddenFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "nope")))
                .when(classManagementService).listClasses(eq(1L), eq(5L));

        mockMvc.perform(get("/api/1/classes").requestAttr(AuthContext.CURRENT_USER_ID, 5L))
                .andExpect(status().isForbidden());
    }

    @Test
    void createClassPostsAndReturnsCreated() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.CREATED).body(new ClassDTO(1L, 1L, "Barbarian", List.of())))
                .when(classManagementService).createClass(eq(1L), eq(99L), any());

        mockMvc.perform(post("/api/1/classes")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType("application/json")
                        .content("{\"name\":\"Barbarian\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Barbarian"));
    }

    @Test
    void deleteClassReturnsOk() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok().build()).when(classManagementService).deleteClass(eq(1L), eq(99L), eq(5L));

        mockMvc.perform(delete("/api/1/classes/5").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk());
    }

    @Test
    void getClassReturnsIt() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(new ClassDTO(5L, 1L, "Barbarian", List.of())))
                .when(classManagementService).getClass(eq(1L), eq(99L), eq(5L));

        mockMvc.perform(get("/api/1/classes/5").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Barbarian"));
    }

    // A campaign class whose DM never touched casterProgression is null on
    // the wire, not coerced to NONE -- the resolver, not this endpoint,
    // decides what an absent value means.
    @Test
    void getClassReturnsNullCasterProgressionAsJsonNullNotCoercedToNone() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        ClassDTO dto = new ClassDTO(5L, 1L, "Barbarian", List.of());
        doReturn(ResponseEntity.ok(dto))
                .when(classManagementService).getClass(eq(1L), eq(99L), eq(5L));

        mockMvc.perform(get("/api/1/classes/5").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.casterProgression").value(nullValue()));
    }

    @Test
    void getClassReturnsASetCasterProgression() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        ClassDTO dto = new ClassDTO(5L, 1L, "Barbarian", List.of());
        dto.setCasterProgression(CasterProgression.FULL);
        doReturn(ResponseEntity.ok(dto))
                .when(classManagementService).getClass(eq(1L), eq(99L), eq(5L));

        mockMvc.perform(get("/api/1/classes/5").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.casterProgression").value("FULL"));
    }

    // --- updateClass ---
    // (formerly renameClass -- the route now also sets casterProgression,
    // so the method name was updated to describe what it actually does.)

    @Test
    void updateClassPutsAndReturnsUpdated() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(new ClassDTO(5L, 1L, "Berserker", List.of())))
                .when(classManagementService).updateClass(eq(1L), eq(99L), eq(5L), any());

        mockMvc.perform(put("/api/1/classes/5")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType("application/json")
                        .content("{\"name\":\"Berserker\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Berserker"));
    }

    @Test
    void updateClassAcceptsCasterProgressionInTheRequestBody() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        ClassDTO returned = new ClassDTO(5L, 1L, "Berserker", List.of());
        returned.setCasterProgression(CasterProgression.FULL);
        doReturn(ResponseEntity.ok(returned))
                .when(classManagementService).updateClass(eq(1L), eq(99L), eq(5L), any());

        mockMvc.perform(put("/api/1/classes/5")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType("application/json")
                        .content("{\"name\":\"Berserker\",\"casterProgression\":\"FULL\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.casterProgression").value("FULL"));

        ArgumentCaptor<UpdateClassRequestDTO> captor = ArgumentCaptor.forClass(UpdateClassRequestDTO.class);
        verify(classManagementService).updateClass(eq(1L), eq(99L), eq(5L), captor.capture());
        assertThat(captor.getValue().getCasterProgression()).isEqualTo(CasterProgression.FULL);
    }

    // Jackson rejects a string outside the enum's members while resolving
    // the @RequestBody, before the controller method (and so the service)
    // ever runs. That's the same thing that already happens for every other
    // enum-typed request field in this API (e.g. ActionRequestDTO.actionType)
    // -- there's no existing precedent for a bespoke {"message": ...} body
    // for this class of error, so this follows that established behaviour
    // rather than inventing a new one.
    @Test
    void updateClassWithAnInvalidCasterProgressionIsRejectedBeforeReachingTheService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);

        mockMvc.perform(put("/api/1/classes/5")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType("application/json")
                        .content("{\"name\":\"Berserker\",\"casterProgression\":\"NOT_A_REAL_PROGRESSION\"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(classManagementService);
    }

    // Unlike an invalid enum string, a null array element is valid JSON --
    // Jackson deserializes it into the List as-is rather than rejecting the
    // request before the controller method runs, so this proves the null
    // reaches the service's mainAbilities validation intact (the service
    // itself, and its 400, are covered by
    // ClassManagementServiceTest.updateRejectsMainAbilitiesContainingANullElement;
    // this only pins the JSON path up to that point).
    @Test
    void updateClassWithANullMainAbilityElementReachesTheServiceAsIs() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.badRequest().body(Map.of("message", "mainAbilities must not repeat or contain null")))
                .when(classManagementService).updateClass(eq(1L), eq(99L), eq(5L), any());

        mockMvc.perform(put("/api/1/classes/5")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType("application/json")
                        .content("{\"name\":\"Runeblade\",\"mainAbilities\":[\"STR\",null]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("mainAbilities must not repeat or contain null"));

        ArgumentCaptor<UpdateClassRequestDTO> captor = ArgumentCaptor.forClass(UpdateClassRequestDTO.class);
        verify(classManagementService).updateClass(eq(1L), eq(99L), eq(5L), captor.capture());
        assertThat(captor.getValue().getMainAbilities()).containsExactly(Ability.STR, null);
    }

    // --- setBudgets ---

    @Test
    void setBudgetsPutsAndReturnsUpdated() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        ClassDTO returned = new ClassDTO(5L, 1L, "Runeblade", List.of());
        returned.setBudgets(List.of(new ClassSpellBudgetRowDTO(1, 2, null)));
        doReturn(ResponseEntity.ok(returned))
                .when(classManagementService).setBudgets(eq(1L), eq(99L), eq(5L), any());

        mockMvc.perform(put("/api/1/classes/5/budgets")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType("application/json")
                        .content("{\"rows\":[{\"classLevel\":1,\"cantripsKnown\":2}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.budgets[0].classLevel").value(1));
    }

    // --- setReplaces (class-model-merge Task 5, D8) ---

    @Test
    void setReplacesPutsAndReturnsUpdated() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        ClassDTO returned = new ClassDTO(5L, 1L, "Cleric (Homebrew)", List.of());
        returned.setReplacesClassId(10L);
        doReturn(ResponseEntity.ok(returned))
                .when(classManagementService).setReplaces(eq(1L), eq(99L), eq(5L), any());

        mockMvc.perform(put("/api/1/classes/5/replaces")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType("application/json")
                        .content("{\"replacesClassId\":10}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.replacesClassId").value(10));

        ArgumentCaptor<ClassReplacesRequestDTO> captor = ArgumentCaptor.forClass(ClassReplacesRequestDTO.class);
        verify(classManagementService).setReplaces(eq(1L), eq(99L), eq(5L), captor.capture());
        assertThat(captor.getValue().getReplacesClassId()).isEqualTo(10L);
    }

    @Test
    void setReplacesWithNullClearsIt() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(new ClassDTO(5L, 1L, "Cleric (Homebrew)", List.of())))
                .when(classManagementService).setReplaces(eq(1L), eq(99L), eq(5L), any());

        mockMvc.perform(put("/api/1/classes/5/replaces")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType("application/json")
                        .content("{\"replacesClassId\":null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.replacesClassId").value(nullValue()));
    }

    @Test
    void setReplacesReturnsBadRequestFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.badRequest().body(Map.of("message", "replacesClassId must be a global class")))
                .when(classManagementService).setReplaces(eq(1L), eq(99L), eq(5L), any());

        mockMvc.perform(put("/api/1/classes/5/replaces")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType("application/json")
                        .content("{\"replacesClassId\":999}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("replacesClassId must be a global class"));
    }

    @Test
    void copyClassPostsTheNameAndReturnsCreated() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        ClassDTO copy = new ClassDTO(12L, 1L, "Battle Priest", List.of());
        copy.setReplacesClassId(10L);
        doReturn(ResponseEntity.status(HttpStatus.CREATED).body(copy))
                .when(classManagementService).copyClass(eq(1L), eq(99L), eq(10L), any());

        mockMvc.perform(post("/api/1/classes/10/copy")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType("application/json")
                        .content("{\"name\":\"Battle Priest\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Battle Priest"))
                .andExpect(jsonPath("$.replacesClassId").value(10));

        ArgumentCaptor<ClassCopyRequestDTO> captor = ArgumentCaptor.forClass(ClassCopyRequestDTO.class);
        verify(classManagementService).copyClass(eq(1L), eq(99L), eq(10L), captor.capture());
        assertThat(captor.getValue().getName()).isEqualTo("Battle Priest");
    }

    // The body is optional: no body means "use the default homebrew name".
    @Test
    void copyClassWithoutABodyPassesNull() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.CREATED).body(new ClassDTO(12L, 1L, "Cleric (Homebrew)", List.of())))
                .when(classManagementService).copyClass(eq(1L), eq(99L), eq(10L), any());

        mockMvc.perform(post("/api/1/classes/10/copy").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Cleric (Homebrew)"));

        verify(classManagementService).copyClass(eq(1L), eq(99L), eq(10L), isNull());
    }

    @Test
    void copyClassReturnsBadRequestFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.badRequest().body(Map.of("message", "only global classes can be copied")))
                .when(classManagementService).copyClass(eq(1L), eq(99L), eq(5L), any());

        mockMvc.perform(post("/api/1/classes/5/copy").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("only global classes can be copied"));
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
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType("application/json")
                        .content("{\"level\":1,\"name\":\"Rage\",\"description\":\"Rage\",\"maxUses\":2,\"regainAt\":\"LONG_REST\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.features[0].description").value("Rage"))
                .andExpect(jsonPath("$.features[0].name").value("Rage"));
    }

    @Test
    void addOptionPostsAndReturnsCreated() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        FeatureDTO option = new FeatureDTO(4L, 1, "+2 to ranged attack rolls.", null, null, List.of(), List.of());
        option.setName("Archery");
        option.setKind(FeatureKind.OPTION);
        FeatureDTO choice = new FeatureDTO(3L, 1, "Pick a fighting style.", null, null, List.of(), List.of());
        choice.setName("Fighting Style");
        choice.setKind(FeatureKind.CHOICE);
        choice.setOptions(List.of(option));
        doReturn(ResponseEntity.status(HttpStatus.CREATED)
                .body(new ClassDTO(2L, 1L, "Fighter", List.of(choice))))
                .when(classManagementService).addOption(eq(1L), eq(9L), eq(2L), eq(3L), any());

        mockMvc.perform(post("/api/1/classes/2/features/3/options")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 9L)
                        .contentType("application/json")
                        .content("{\"name\":\"Archery\",\"description\":\"+2 to ranged attack rolls.\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.features[0].kind").value("CHOICE"))
                .andExpect(jsonPath("$.features[0].options[0].name").value("Archery"))
                .andExpect(jsonPath("$.features[0].options[0].kind").value("OPTION"));

        ArgumentCaptor<OptionRequestDTO> captor = ArgumentCaptor.forClass(OptionRequestDTO.class);
        verify(classManagementService).addOption(eq(1L), eq(9L), eq(2L), eq(3L), captor.capture());
        assertThat(captor.getValue().getName()).isEqualTo("Archery");
        assertThat(captor.getValue().getDescription()).isEqualTo("+2 to ranged attack rolls.");
    }

    @Test
    void editFeaturePutsAndReturnsUpdated() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(new ClassDTO(5L, 1L, "Barbarian", List.of())))
                .when(classManagementService).editFeature(eq(1L), eq(99L), eq(5L), eq(20L), any());

        mockMvc.perform(put("/api/1/classes/5/features/20")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType("application/json")
                        .content("{\"level\":2,\"description\":\"Rage (updated)\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void removeFeatureReturnsOk() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(new ClassDTO(5L, 1L, "Barbarian", List.of())))
                .when(classManagementService).removeFeature(eq(1L), eq(99L), eq(5L), eq(20L));

        mockMvc.perform(delete("/api/1/classes/5/features/20").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk());
    }

    @Test
    void addActionPostsAndReturnsCreated() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.CREATED).body(new ClassDTO(5L, 1L, "Barbarian", List.of())))
                .when(classManagementService).addAction(eq(1L), eq(99L), eq(5L), eq(20L), any());

        mockMvc.perform(post("/api/1/classes/5/features/20/actions")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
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
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType("application/json")
                        .content("{\"actionType\":\"BONUS_ACTION\",\"isAttack\":false,\"name\":\"Rage\",\"description\":\"Rage\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void removeActionReturnsOk() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(new ClassDTO(5L, 1L, "Barbarian", List.of())))
                .when(classManagementService).removeAction(eq(1L), eq(99L), eq(5L), eq(20L), eq(30L));

        mockMvc.perform(delete("/api/1/classes/5/features/20/actions/30").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk());
    }

    @Test
    void addPassivePostsAndReturnsCreated() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.CREATED).body(new ClassDTO(5L, 1L, "Barbarian", List.of())))
                .when(classManagementService).addPassive(eq(1L), eq(99L), eq(5L), eq(20L), any());

        mockMvc.perform(post("/api/1/classes/5/features/20/passives")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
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
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType("application/json")
                        .content("{\"name\":\"Unarmored Defense\",\"description\":\"AC bonus\",\"effects\":[]}"))
                .andExpect(status().isOk());
    }

    @Test
    void removePassiveReturnsOk() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(new ClassDTO(5L, 1L, "Barbarian", List.of())))
                .when(classManagementService).removePassive(eq(1L), eq(99L), eq(5L), eq(20L), eq(30L));

        mockMvc.perform(delete("/api/1/classes/5/features/20/passives/30").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk());
    }

    @Test
    void addEffectPostsAndReturnsCreated() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.CREATED).body(new ClassDTO(5L, 1L, "Barbarian", List.of())))
                .when(classManagementService).addEffect(eq(1L), eq(99L), eq(5L), eq(20L), eq(30L), any());

        mockMvc.perform(post("/api/1/classes/5/features/20/passives/30/effects")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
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
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType("application/json")
                        .content("{\"effectType\":\"CONDITION\",\"condition\":\"POISONED\",\"mode\":\"IMMUNE\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void removeEffectReturnsOk() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(new ClassDTO(5L, 1L, "Barbarian", List.of())))
                .when(classManagementService).removeEffect(eq(1L), eq(99L), eq(5L), eq(20L), eq(30L), eq("CONDITION"), eq(40L));

        mockMvc.perform(delete("/api/1/classes/5/features/20/passives/30/effects/CONDITION/40").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk());
    }
}
