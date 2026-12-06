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
import org.wolvitor.PotionCraft.services.TeamUpService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.PotionCraft.InitiateTeamUpRequestDTO;
import org.wolvitor.dtos.PotionCraft.TeamUpRollRequestDTO;
import org.wolvitor.dtos.PotionCraft.TeamUpSessionDTO;
import org.wolvitor.enums.TeamUpMode;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TeamUpController.class)
class TeamUpControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private TeamUpService teamUpService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    @Test
    void initiateReturnsCreatedSession() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        TeamUpSessionDTO dto = new TeamUpSessionDTO(500L, 1L, 10L, TeamUpMode.LEARNING, 0, null, List.of(), true);
        doReturn(ResponseEntity.status(HttpStatus.CREATED).body(dto))
                .when(teamUpService).initiate(eq(1L), eq(99L), any(InitiateTeamUpRequestDTO.class));

        mockMvc.perform(post("/api/potioncraft/1/teamup")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new InitiateTeamUpRequestDTO(10L, List.of(5L, 6L)))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(500));
    }

    @Test
    void initiateReturnsForbiddenFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "nope")))
                .when(teamUpService).initiate(eq(1L), eq(5L), any(InitiateTeamUpRequestDTO.class));

        mockMvc.perform(post("/api/potioncraft/1/teamup")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 5L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new InitiateTeamUpRequestDTO(10L, List.of(5L, 6L)))))
                .andExpect(status().isForbidden());
    }

    @Test
    void rollCallsServiceAndReturnsResult() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok().build())
                .when(teamUpService).roll(eq(1L), eq(500L), eq(99L), any(TeamUpRollRequestDTO.class));

        mockMvc.perform(post("/api/potioncraft/1/teamup/500/roll")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TeamUpRollRequestDTO(List.of()))))
                .andExpect(status().isOk());
    }

    @Test
    void abortCallsServiceAndReturnsResult() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok().build()).when(teamUpService).abort(eq(1L), eq(500L), eq(99L));

        mockMvc.perform(post("/api/potioncraft/1/teamup/500/abort").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk());
    }
}
