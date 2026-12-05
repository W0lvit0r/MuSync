package org.wolvitor.Inventory.controller;

import org.wolvitor.common.auth.AuthContext;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.wolvitor.Inventory.services.ItemAbilityService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.Classes.ActionRequestDTO;
import org.wolvitor.dtos.Classes.ConditionEffectRequestDTO;
import org.wolvitor.dtos.Classes.EffectRequestDTO;
import org.wolvitor.dtos.Classes.PassiveRequestDTO;
import org.wolvitor.dtos.common.CatalogItemDTO;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CatalogItemAbilityController.class)
class CatalogItemAbilityControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ItemAbilityService itemAbilityService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    private static CatalogItemDTO ring() {
        return new CatalogItemDTO(10L, "Ring of Embers", null, ItemType.MAGIC_ITEMS, Rarity.RARE, 0.1);
    }

    @Test
    void actionRoutes() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.CREATED).body(ring()))
                .when(itemAbilityService).addAction(eq(1L), eq(99L), eq(10L), any(ActionRequestDTO.class));
        doReturn(ResponseEntity.ok(ring()))
                .when(itemAbilityService).editAction(eq(1L), eq(99L), eq(10L), eq(70L), any(ActionRequestDTO.class));
        doReturn(ResponseEntity.ok(ring())).when(itemAbilityService).removeAction(1L, 99L, 10L, 70L);

        mockMvc.perform(post("/api/1/catalog/10/actions").requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"actionType\":\"ACTION\",\"isAttack\":false,\"description\":\"Glow\",\"requiresAttunement\":true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Ring of Embers"))
                .andExpect(jsonPath("$.actions").isArray());
        mockMvc.perform(put("/api/1/catalog/10/actions/70").requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"actionType\":\"ACTION\",\"description\":\"Glow\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/1/catalog/10/actions/70").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk());

        ArgumentCaptor<ActionRequestDTO> captor = ArgumentCaptor.forClass(ActionRequestDTO.class);
        verify(itemAbilityService).addAction(eq(1L), eq(99L), eq(10L), captor.capture());
        assertThat(captor.getValue().getRequiresAttunement()).isTrue();
        assertThat(captor.getValue().getAttack()).isFalse();
    }

    @Test
    void passiveRoutes() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.CREATED).body(ring()))
                .when(itemAbilityService).addPassive(eq(1L), eq(99L), eq(10L), any(PassiveRequestDTO.class));
        doReturn(ResponseEntity.ok(ring()))
                .when(itemAbilityService).editPassive(eq(1L), eq(99L), eq(10L), eq(40L), any(PassiveRequestDTO.class));
        doReturn(ResponseEntity.ok(ring())).when(itemAbilityService).removePassive(1L, 99L, 10L, 40L);

        mockMvc.perform(post("/api/1/catalog/10/passives").requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Warmth\",\"description\":\"Cozy.\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(put("/api/1/catalog/10/passives/40").requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Heat\",\"description\":\"Hot.\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/1/catalog/10/passives/40").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk());
    }

    @Test
    void effectRoutesParseThePolymorphicBody() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.CREATED).body(ring()))
                .when(itemAbilityService).addEffect(eq(1L), eq(99L), eq(10L), eq(40L), any(EffectRequestDTO.class));
        doReturn(ResponseEntity.ok(ring()))
                .when(itemAbilityService).editEffect(eq(1L), eq(99L), eq(10L), eq(40L), eq("CONDITION"), eq(50L), any(EffectRequestDTO.class));
        doReturn(ResponseEntity.ok(ring()))
                .when(itemAbilityService).removeEffect(1L, 99L, 10L, 40L, "CONDITION", 50L);
        String body = "{\"effectType\":\"CONDITION\",\"condition\":\"" + org.wolvitor.enums.Conditions.values()[0].name()
                + "\",\"mode\":\"IMMUNE\"}";

        mockMvc.perform(post("/api/1/catalog/10/passives/40/effects").requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        mockMvc.perform(put("/api/1/catalog/10/passives/40/effects/CONDITION/50").requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/1/catalog/10/passives/40/effects/CONDITION/50").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk());

        ArgumentCaptor<EffectRequestDTO> captor = ArgumentCaptor.forClass(EffectRequestDTO.class);
        verify(itemAbilityService).addEffect(eq(1L), eq(99L), eq(10L), eq(40L), captor.capture());
        assertThat(captor.getValue()).isInstanceOf(ConditionEffectRequestDTO.class);
    }

    @Test
    void serviceErrorsPassThrough() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.FORBIDDEN).body(java.util.Map.of("message", "global items can't be changed")))
                .when(itemAbilityService).removeAction(1L, 99L, 11L, 70L);

        mockMvc.perform(delete("/api/1/catalog/11/actions/70").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("global items can't be changed"));
    }
}
