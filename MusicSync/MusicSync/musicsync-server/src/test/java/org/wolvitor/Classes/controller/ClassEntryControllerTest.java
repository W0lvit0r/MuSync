package org.wolvitor.Classes.controller;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.wolvitor.Classes.services.ClassEntryAssignmentService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.Classes.ClassEntryAssignmentRequestDTO;
import org.wolvitor.dtos.Classes.ClassEntryDTO;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ClassEntryController.class)
class ClassEntryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ClassEntryAssignmentService classEntryAssignmentService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    @Test
    void listReturnsEntries() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(List.of(new ClassEntryDTO(20L, 7L, "Aria", "Cleric", 3, 10L, "Cleric"))))
                .when(classEntryAssignmentService).list(eq(1L), eq(99L));

        mockMvc.perform(get("/api/1/class-entries").param("userId", "99"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].entryId").value(20))
                .andExpect(jsonPath("$[0].characterName").value("Aria"))
                .andExpect(jsonPath("$[0].className").value("Cleric"));
    }

    @Test
    void listReturnsForbiddenFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "only the campaign's DM can access DM-Space")))
                .when(classEntryAssignmentService).list(eq(1L), eq(5L));

        mockMvc.perform(get("/api/1/class-entries").param("userId", "5"))
                .andExpect(status().isForbidden());
    }

    @Test
    void assignPutsAndReturnsUpdated() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(new ClassEntryDTO(20L, 7L, "Aria", "Cleric", 3, 10L, "Cleric")))
                .when(classEntryAssignmentService).assign(eq(1L), eq(99L), eq(20L), any());

        mockMvc.perform(put("/api/1/class-entries/20")
                        .param("userId", "99")
                        .contentType("application/json")
                        .content("{\"classId\":10}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.classId").value(10));

        ArgumentCaptor<ClassEntryAssignmentRequestDTO> captor = ArgumentCaptor.forClass(ClassEntryAssignmentRequestDTO.class);
        verify(classEntryAssignmentService).assign(eq(1L), eq(99L), eq(20L), captor.capture());
        assertThat(captor.getValue().getClassId()).isEqualTo(10L);
    }

    @Test
    void assignReturnsBadRequestFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.badRequest().body(Map.of("message", "classId is required")))
                .when(classEntryAssignmentService).assign(eq(1L), eq(99L), eq(20L), any());

        mockMvc.perform(put("/api/1/class-entries/20")
                        .param("userId", "99")
                        .contentType("application/json")
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("classId is required"));
    }

    @Test
    void assignReturnsNotFoundFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.notFound().build())
                .when(classEntryAssignmentService).assign(eq(1L), eq(99L), eq(999L), any());

        mockMvc.perform(put("/api/1/class-entries/999")
                        .param("userId", "99")
                        .contentType("application/json")
                        .content("{\"classId\":10}"))
                .andExpect(status().isNotFound());
    }
}
