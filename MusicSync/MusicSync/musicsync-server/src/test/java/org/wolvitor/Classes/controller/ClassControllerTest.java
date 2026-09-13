package org.wolvitor.Classes.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.wolvitor.Classes.services.ClassManagementService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.Classes.ClassDTO;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ClassController.class)
class ClassControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ClassManagementService classManagementService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    @Test
    void listClassesReturnsThem() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(List.of(new ClassDTO(1L, 1L, "Barbarian", List.of()))))
                .when(classManagementService).listClasses(eq(1L), eq(99L));

        mockMvc.perform(get("/api/1/classes").param("userId", "99"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Barbarian"));
    }

    @Test
    void listClassesReturnsForbiddenFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "nope")))
                .when(classManagementService).listClasses(eq(1L), eq(5L));

        mockMvc.perform(get("/api/1/classes").param("userId", "5"))
                .andExpect(status().isForbidden());
    }

    @Test
    void createClassPostsAndReturnsCreated() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.CREATED).body(new ClassDTO(1L, 1L, "Barbarian", List.of())))
                .when(classManagementService).createClass(eq(1L), eq(99L), any());

        mockMvc.perform(post("/api/1/classes")
                        .param("userId", "99")
                        .contentType("application/json")
                        .content("{\"name\":\"Barbarian\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Barbarian"));
    }

    @Test
    void deleteClassReturnsOk() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok().build()).when(classManagementService).deleteClass(eq(1L), eq(99L), eq(5L));

        mockMvc.perform(delete("/api/1/classes/5").param("userId", "99"))
                .andExpect(status().isOk());
    }
}
