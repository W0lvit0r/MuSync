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
import org.wolvitor.PotionCraft.services.RecipeLearnService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.PotionCraft.LearnRequestDTO;
import org.wolvitor.dtos.PotionCraft.LearnResponseDTO;
import org.wolvitor.enums.DieType;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RecipeLearnController.class)
class RecipeLearnControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private RecipeLearnService recipeLearnService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    @Test
    void learnReturnsRollResultOnSuccess() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);

        LearnResponseDTO responseBody = new LearnResponseDTO(4, 6, 12, false);
        doReturn(ResponseEntity.ok(responseBody))
                .when(recipeLearnService).learn(eq(5L), eq(10L), eq(1L), any(LearnRequestDTO.class));

        LearnRequestDTO request = new LearnRequestDTO(DieType.D6, 2);

        mockMvc.perform(post("/api/potioncraft/5/recipes/10/learn")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roll").value(4))
                .andExpect(jsonPath("$.total").value(6))
                .andExpect(jsonPath("$.learnedAmount").value(12))
                .andExpect(jsonPath("$.learned").value(false));
    }

    @Test
    void learnReturnsConflictWhenAlreadyLearned() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);

        doReturn(ResponseEntity.status(HttpStatus.CONFLICT).body(java.util.Map.of("message", "recipe already learned")))
                .when(recipeLearnService).learn(eq(5L), eq(10L), eq(1L), any(LearnRequestDTO.class));

        LearnRequestDTO request = new LearnRequestDTO(DieType.D6, 0);

        mockMvc.perform(post("/api/potioncraft/5/recipes/10/learn")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }

    @Test
    void learnReturns401WhenNoAuthenticatedUser() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);

        LearnRequestDTO request = new LearnRequestDTO(DieType.D6, 0);

        mockMvc.perform(post("/api/potioncraft/5/recipes/10/learn")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }
}
