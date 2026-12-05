package org.wolvitor.CharacterSheet.controller;

import org.wolvitor.common.auth.AuthContext;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.wolvitor.CharacterSheet.services.CharacterUseStateService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.CharacterSheet.RestRequestDTO;
import org.wolvitor.dtos.CharacterSheet.UseStateRequestDTO;
import org.wolvitor.enums.RegainAt;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// M5: pins the controller's exact paths, the userId request param, and the
// two request/response body shapes, mirroring SubclassControllerTest's
// mocking style -- the service is mocked, so this never touches Postgres.
@WebMvcTest(CharacterUseStateController.class)
class CharacterUseStateControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CharacterUseStateService characterUseStateService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    @Test
    void setUseStatePutsToTheUseStatePathAndDelegatesToTheService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(Map.of("used", 1)))
                .when(characterUseStateService).setUseState(eq(1L), eq(99L), eq(7L), any());

        mockMvc.perform(put("/api/1/characters/7/use-state")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType("application/json")
                        .content("{\"spellEffectId\":5,\"used\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.used").value(1));

        ArgumentCaptor<UseStateRequestDTO> captor = ArgumentCaptor.forClass(UseStateRequestDTO.class);
        verify(characterUseStateService).setUseState(eq(1L), eq(99L), eq(7L), captor.capture());
        assertThat(captor.getValue().getSpellEffectId()).isEqualTo(5L);
        assertThat(captor.getValue().getFeatureId()).isNull();
        assertThat(captor.getValue().getUsed()).isEqualTo(1);
    }

    @Test
    void setUseStateReturnsTheServiceResponseVerbatimOnError() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.badRequest().body(Map.of("message", "exactly one of featureId and spellEffectId must be set")))
                .when(characterUseStateService).setUseState(eq(1L), eq(99L), eq(7L), any());

        mockMvc.perform(put("/api/1/characters/7/use-state")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType("application/json")
                        .content("{\"used\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("exactly one of featureId and spellEffectId must be set"));
    }

    @Test
    void restPostsToTheRestPathAndDelegatesToTheService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(Map.of("cleared", 2)))
                .when(characterUseStateService).rest(eq(1L), eq(99L), eq(7L), any());

        mockMvc.perform(post("/api/1/characters/7/rest")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType("application/json")
                        .content("{\"restType\":\"LONG_REST\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cleared").value(2));

        ArgumentCaptor<RestRequestDTO> captor = ArgumentCaptor.forClass(RestRequestDTO.class);
        verify(characterUseStateService).rest(eq(1L), eq(99L), eq(7L), captor.capture());
        assertThat(captor.getValue().getRestType()).isEqualTo(RegainAt.LONG_REST);
    }

    @Test
    void restReturnsTheServiceResponseVerbatimOnError() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("message",
                                "only the character's owner or the campaign's DM can change this character's use state")))
                .when(characterUseStateService).rest(eq(1L), eq(5L), eq(7L), any());

        mockMvc.perform(post("/api/1/characters/7/rest")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 5L)
                        .contentType("application/json")
                        .content("{\"restType\":\"SHORT_REST\"}"))
                .andExpect(status().isForbidden());
    }
}
