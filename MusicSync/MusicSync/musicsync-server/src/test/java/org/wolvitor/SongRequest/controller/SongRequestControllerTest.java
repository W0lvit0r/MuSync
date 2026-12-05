package org.wolvitor.SongRequest.controller;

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
import org.wolvitor.SongRequest.services.SongRequestService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.SongRequest.CreateSongRequestDTO;
import org.wolvitor.dtos.SongRequest.SongRequestDTO;
import org.wolvitor.enums.SourceType;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SongRequestController.class)
class SongRequestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private SongRequestService songRequestService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    private SongRequestDTO songRequestDto() {
        return new SongRequestDTO(50L, 5L, "Player One", 7L, "Song A", "Some Artist", SourceType.REMOTE, Instant.now());
    }

    @Test
    void createReturnsCreatedRequest() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.CREATED).body(songRequestDto()))
                .when(songRequestService).create(eq(1L), eq(5L), any(CreateSongRequestDTO.class));

        mockMvc.perform(post("/api/1/song-requests")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 5L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateSongRequestDTO(7L))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Song A"));
    }

    @Test
    void listPendingReturnsRequests() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(List.of(songRequestDto())))
                .when(songRequestService).listPending(eq(1L), eq(99L));

        mockMvc.perform(get("/api/1/song-requests").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Song A"));
    }

    @Test
    void listPendingReturnsForbiddenFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "nope")))
                .when(songRequestService).listPending(eq(1L), eq(5L));

        mockMvc.perform(get("/api/1/song-requests").requestAttr(AuthContext.CURRENT_USER_ID, 5L))
                .andExpect(status().isForbidden());
    }

    @Test
    void declineCallsServiceAndReturnsResult() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok().build()).when(songRequestService).decline(eq(1L), eq(50L), eq(99L));

        mockMvc.perform(delete("/api/1/song-requests/50").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk());
    }

    @Test
    void playCallsServiceAndReturnsResult() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok().build()).when(songRequestService).play(eq(1L), eq(50L), eq(99L));

        mockMvc.perform(post("/api/1/song-requests/50/play").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk());
    }
}
