package org.wolvitor.Classes.controller;

import org.wolvitor.common.auth.AuthContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.wolvitor.Classes.services.SpeciesEntryService;
import org.wolvitor.common.JwtInterceptor;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SpeciesEntryController.class)
class SpeciesEntryControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private SpeciesEntryService speciesEntryService;
    @MockitoBean private JwtInterceptor jwtInterceptor;

    @Test
    void assignPassesTheBody() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.OK).build())
                .when(speciesEntryService).assign(eq(1L), eq(99L), eq(3L), any());

        mockMvc.perform(put("/api/1/species-entries/3").requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"speciesId\":4}"))
                .andExpect(status().isOk());

        verify(speciesEntryService).assign(eq(1L), eq(99L), eq(3L), argThat(r -> r.getSpeciesId() == 4L));
    }
}
