package org.wolvitor.PotionCraft.controller;

import org.wolvitor.common.auth.AuthContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.wolvitor.PotionCraft.services.BrewService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.PotionCraft.BrewRollRequestDTO;
import org.wolvitor.dtos.PotionCraft.BrewRollResponseDTO;
import org.wolvitor.dtos.PotionCraft.BrewStartResponseDTO;
import org.wolvitor.enums.BrewOutcome;
import org.wolvitor.enums.DieType;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(BrewController.class)
class BrewControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private BrewService brewService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    @Test
    void startReturnsSessionOnSuccess() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(new BrewStartResponseDTO(999L, 0, 0, 4, 15)))
                .when(brewService).start(eq(5L), eq(10L), eq(1L));

        mockMvc.perform(post("/api/potioncraft/5/recipes/10/brew/start").requestAttr(AuthContext.CURRENT_USER_ID, 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessionId").value(999))
                .andExpect(jsonPath("$.hours").value(4))
                .andExpect(jsonPath("$.dc").value(15));
    }

    @Test
    void startReturns401WhenNoAuthenticatedUser() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);

        mockMvc.perform(post("/api/potioncraft/5/recipes/10/brew/start"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rollReturnsOutcomeOnSuccess() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(new BrewRollResponseDTO(4, 4, 18, 4, BrewOutcome.SUCCESS, null)))
                .when(brewService).roll(eq(5L), eq(999L), eq(1L), any(BrewRollRequestDTO.class));

        BrewRollRequestDTO request = new BrewRollRequestDTO(DieType.D6, 0);

        mockMvc.perform(post("/api/potioncraft/5/brew/999/roll")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("SUCCESS"))
                .andExpect(jsonPath("$.brewingProgress").value(18));
    }

    @Test
    void abortReturnsOkOnSuccess() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        when(brewService.abort(eq(5L), eq(999L), eq(1L))).thenReturn(ResponseEntity.ok().build());

        mockMvc.perform(post("/api/potioncraft/5/brew/999/abort").requestAttr(AuthContext.CURRENT_USER_ID, 1L))
                .andExpect(status().isOk());
    }

    @Test
    void abortReturns404WhenServiceReportsNotFound() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        when(brewService.abort(eq(5L), eq(999L), eq(1L))).thenReturn(ResponseEntity.notFound().build());

        mockMvc.perform(post("/api/potioncraft/5/brew/999/abort").requestAttr(AuthContext.CURRENT_USER_ID, 1L))
                .andExpect(status().isNotFound());
    }
}
