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
import org.wolvitor.ConsentSheet.services.ConsentItemService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.ConsentSheet.ConsentItemDTO;
import org.wolvitor.dtos.ConsentSheet.ConsentItemRequestDTO;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ConsentItemController.class)
class ConsentItemControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ConsentItemService consentItemService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    @Test
    void listReturnsTheBlueprint() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(List.of(new ConsentItemDTO(10L, "Blood", "desc", 1))))
                .when(consentItemService).listItems(eq(1L), eq(9L));

        mockMvc.perform(get("/api/1/consent-items").requestAttr(AuthContext.CURRENT_USER_ID, 9L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(10))
                .andExpect(jsonPath("$[0].name").value("Blood"));
    }

    @Test
    void listIsForbiddenForANonDm() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("message", "only the campaign's DM can edit the consent sheet")))
                .when(consentItemService).listItems(eq(1L), eq(5L));

        mockMvc.perform(get("/api/1/consent-items").requestAttr(AuthContext.CURRENT_USER_ID, 5L))
                .andExpect(status().isForbidden());
    }

    @Test
    void createPostsTheNameAndReturns201() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.CREATED).body(new ConsentItemDTO(12L, "Clowns", null, 9)))
                .when(consentItemService).createItem(eq(1L), eq(9L), any(ConsentItemRequestDTO.class));

        mockMvc.perform(post("/api/1/consent-items")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 9L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ConsentItemRequestDTO("Clowns", null))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(12))
                .andExpect(jsonPath("$.name").value("Clowns"));
    }

    @Test
    void createSurfacesTheDuplicateNameConflict() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("message", "a topic with that name already exists in this campaign")))
                .when(consentItemService).createItem(eq(1L), eq(9L), any(ConsentItemRequestDTO.class));

        mockMvc.perform(post("/api/1/consent-items")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 9L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ConsentItemRequestDTO("Blood", null))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("a topic with that name already exists in this campaign"));
    }

    @Test
    void renamePatchesTheItem() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(new ConsentItemDTO(10L, "Gore", null, 1)))
                .when(consentItemService).renameItem(eq(1L), eq(9L), eq(10L), any(ConsentItemRequestDTO.class));

        mockMvc.perform(patch("/api/1/consent-items/10")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 9L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ConsentItemRequestDTO("Gore", null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Gore"));
    }

    @Test
    void deleteReturns204() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.noContent().build())
                .when(consentItemService).deleteItem(eq(1L), eq(9L), eq(10L));

        mockMvc.perform(delete("/api/1/consent-items/10").requestAttr(AuthContext.CURRENT_USER_ID, 9L))
                .andExpect(status().isNoContent());
    }
}
