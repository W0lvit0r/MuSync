package org.wolvitor.ConsentSheet.controller;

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
import org.wolvitor.ConsentSheet.services.ConsentSheetService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.ConsentSheet.ConsentColorCountsDTO;
import org.wolvitor.dtos.ConsentSheet.ConsentSelectionRequestDTO;
import org.wolvitor.dtos.ConsentSheet.ConsentSheetEntryDTO;
import org.wolvitor.dtos.ConsentSheet.ConsentTopicSummaryDTO;
import org.wolvitor.dtos.ConsentSheet.UpsertConsentSheetRequestDTO;
import org.wolvitor.enums.ConsentColor;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ConsentSheetController.class)
class ConsentSheetControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ConsentSheetService consentSheetService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    @Test
    void getSheetReturnsTheSheet() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(List.of(new ConsentSheetEntryDTO(1L, "Blood", "desc", null))))
                .when(consentSheetService).getSheet(eq(1L), eq(5L));

        mockMvc.perform(get("/api/1/consent-sheet").requestAttr(AuthContext.CURRENT_USER_ID, 5L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].topicName").value("Blood"))
                .andExpect(jsonPath("$[0].color").doesNotExist());
    }

    @Test
    void upsertSheetPostsSelectionsAndReturnsUpdatedSheet() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        UpsertConsentSheetRequestDTO request =
                new UpsertConsentSheetRequestDTO(List.of(new ConsentSelectionRequestDTO(1L, ConsentColor.YELLOW)));
        doReturn(ResponseEntity.ok(List.of(new ConsentSheetEntryDTO(1L, "Blood", "desc", ConsentColor.YELLOW))))
                .when(consentSheetService).upsertSheet(eq(1L), eq(5L), any(UpsertConsentSheetRequestDTO.class));

        mockMvc.perform(post("/api/1/consent-sheet")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 5L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].color").value("YELLOW"));
    }

    @Test
    void upsertSheetReturnsBadRequestFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.badRequest().body(Map.of("message", "selections is required")))
                .when(consentSheetService).upsertSheet(eq(1L), eq(5L), any(UpsertConsentSheetRequestDTO.class));

        mockMvc.perform(post("/api/1/consent-sheet")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 5L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpsertConsentSheetRequestDTO(List.of()))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getSummaryReturnsFlaggedTopics() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(List.of(
                new ConsentTopicSummaryDTO(1L, "Blood", ConsentColor.RED, new ConsentColorCountsDTO(2, 1, 1)))))
                .when(consentSheetService).getSummary(eq(1L), eq(99L));

        mockMvc.perform(get("/api/1/consent-summary").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].worst").value("RED"))
                .andExpect(jsonPath("$[0].counts.red").value(1));
    }

    @Test
    void getSummaryReturnsForbiddenFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "nope")))
                .when(consentSheetService).getSummary(eq(1L), eq(5L));

        mockMvc.perform(get("/api/1/consent-summary").requestAttr(AuthContext.CURRENT_USER_ID, 5L))
                .andExpect(status().isForbidden());
    }
}
