package org.wolvitor.Presence.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.wolvitor.Presence.services.PlayerBoardService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.Presence.OnlinePlayerDTO;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PlayerBoardController.class)
class PlayerBoardControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PlayerBoardService playerBoardService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    @Test
    void getOnlinePlayersReturnsTheCurrentBoard() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        when(playerBoardService.getOnlinePlayers(1L))
                .thenReturn(List.of(new OnlinePlayerDTO(5L, "Player One", false)));

        mockMvc.perform(get("/api/1/players/online"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userId").value(5))
                .andExpect(jsonPath("$[0].name").value("Player One"))
                .andExpect(jsonPath("$[0].dungeonMaster").value(false));
    }
}
