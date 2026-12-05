package org.wolvitor.Scheduling.controller;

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
import org.wolvitor.Scheduling.services.SchedulingService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.Scheduling.DayColorDTO;
import org.wolvitor.dtos.Scheduling.PossibleSessionWindowDTO;
import org.wolvitor.dtos.Scheduling.SchedulingSheetDTO;
import org.wolvitor.dtos.Scheduling.StrikeoutToggleRequestDTO;
import org.wolvitor.dtos.Scheduling.UpsertSchedulingSheetRequestDTO;
import org.wolvitor.enums.AvailabilityColor;

import java.time.LocalDate;
import java.time.LocalTime;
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

@WebMvcTest(SchedulingController.class)
class SchedulingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private SchedulingService schedulingService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    @Test
    void getSheetReturnsTheSheet() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(new SchedulingSheetDTO(
                List.of(new DayColorDTO(LocalDate.of(2026, 9, 7), AvailabilityColor.GREEN)), List.of(), List.of())))
                .when(schedulingService).getSheet(eq(1L), eq(5L));

        mockMvc.perform(get("/api/1/scheduling-sheet").requestAttr(AuthContext.CURRENT_USER_ID, 5L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dayColors[0].date").value("2026-09-07"))
                .andExpect(jsonPath("$.dayColors[0].color").value("GREEN"));
    }

    @Test
    void upsertSheetPostsBodyAndReturnsRefreshedSheet() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        UpsertSchedulingSheetRequestDTO request = new UpsertSchedulingSheetRequestDTO(
                List.of(new DayColorDTO(LocalDate.of(2026, 9, 7), AvailabilityColor.RED)), null, null);
        doReturn(ResponseEntity.ok(new SchedulingSheetDTO(
                List.of(new DayColorDTO(LocalDate.of(2026, 9, 7), AvailabilityColor.RED)), List.of(), List.of())))
                .when(schedulingService).upsertSheet(eq(1L), eq(5L), any(UpsertSchedulingSheetRequestDTO.class));

        mockMvc.perform(post("/api/1/scheduling-sheet")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 5L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dayColors[0].color").value("RED"));
    }

    @Test
    void upsertSheetReturnsBadRequestFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.badRequest().body(Map.of("message", "duplicate date in dayColors")))
                .when(schedulingService).upsertSheet(eq(1L), eq(5L), any(UpsertSchedulingSheetRequestDTO.class));

        mockMvc.perform(post("/api/1/scheduling-sheet")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 5L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpsertSchedulingSheetRequestDTO(null, null, null))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getStrikeoutsReturnsDateList() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(List.of(LocalDate.of(2026, 9, 10))))
                .when(schedulingService).getStrikeouts(eq(1L));

        mockMvc.perform(get("/api/1/scheduling-strikeouts").requestAttr(AuthContext.CURRENT_USER_ID, 5L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value("2026-09-10"));
    }

    @Test
    void toggleStrikeoutReturnsForbiddenFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "nope")))
                .when(schedulingService).toggleStrikeout(eq(1L), eq(5L), any(StrikeoutToggleRequestDTO.class));

        mockMvc.perform(post("/api/1/scheduling-strikeouts")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 5L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new StrikeoutToggleRequestDTO(LocalDate.of(2026, 9, 10)))))
                .andExpect(status().isForbidden());
    }

    @Test
    void getPossibleDatesReturnsWindowsAndForwardsPlayerIds() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(List.of(
                new PossibleSessionWindowDTO(LocalDate.of(2026, 9, 7), LocalTime.of(12, 0), LocalTime.of(17, 0), false))))
                .when(schedulingService).getPossibleDates(eq(1L), eq(99L), eq(List.of(5L, 6L)));

        mockMvc.perform(get("/api/1/scheduling-possible-dates")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .param("playerIds", "5,6"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].startTime").value("12:00:00"))
                .andExpect(jsonPath("$[0].endTime").value("17:00:00"));
    }

    @Test
    void getPossibleDatesWithoutPlayerIdsPassesNull() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(List.of()))
                .when(schedulingService).getPossibleDates(eq(1L), eq(99L), isNull());

        mockMvc.perform(get("/api/1/scheduling-possible-dates").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk());
    }
}
