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
import org.wolvitor.Classes.services.BackgroundService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.Backgrounds.BackgroundRequestDTO;
import org.wolvitor.dtos.Backgrounds.BackgroundSummaryDTO;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(BackgroundController.class)
class BackgroundControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private BackgroundService backgroundService;
    @MockitoBean private JwtInterceptor jwtInterceptor;

    @Test
    void theListMarksGlobalBackgrounds() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        BackgroundSummaryDTO dto = new BackgroundSummaryDTO();
        dto.setId(1L);
        dto.setName("Acolyte");
        dto.setGlobal(true);
        doReturn(ResponseEntity.ok(List.of(dto))).when(backgroundService).listBackgrounds(eq(1L), eq(99L));

        mockMvc.perform(get("/api/1/backgrounds").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Acolyte"))
                .andExpect(jsonPath("$[0].global").value(true));

        verify(backgroundService).listBackgrounds(1L, 99L);
    }

    @Test
    void createPassesTheBodyIncludingEquipment() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.CREATED).build())
                .when(backgroundService).createBackground(eq(1L), eq(99L), any());

        mockMvc.perform(post("/api/1/backgrounds").requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Hermit (Nox)\",\"gold\":5,\"equipment\":"
                                + "[{\"quantity\":2,\"label\":\"Light\",\"itemIds\":[7,8]}]}"))
                .andExpect(status().isCreated());

        verify(backgroundService).createBackground(eq(1L), eq(99L), argThat((BackgroundRequestDTO r) ->
                r.getName().equals("Hermit (Nox)") && r.getGold() == 5
                        && r.getEquipment().get(0).getQuantity() == 2
                        && r.getEquipment().get(0).getLabel().equals("Light")
                        && r.getEquipment().get(0).getItemIds().equals(List.of(7L, 8L))));
    }

    @Test
    void getUpdateAndDeleteUseTheBackgroundId() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok().build()).when(backgroundService).getBackground(eq(1L), eq(99L), eq(2L));
        doReturn(ResponseEntity.ok().build()).when(backgroundService).updateBackground(eq(1L), eq(99L), eq(2L), any());
        doReturn(ResponseEntity.ok().build()).when(backgroundService).deleteBackground(eq(1L), eq(99L), eq(2L));

        mockMvc.perform(get("/api/1/backgrounds/2").requestAttr(AuthContext.CURRENT_USER_ID, 99L)).andExpect(status().isOk());
        mockMvc.perform(put("/api/1/backgrounds/2").requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Hermit (Nox)\",\"gold\":0,\"equipment\":[]}"))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/1/backgrounds/2").requestAttr(AuthContext.CURRENT_USER_ID, 99L)).andExpect(status().isOk());

        verify(backgroundService).getBackground(1L, 99L, 2L);
        verify(backgroundService).updateBackground(eq(1L), eq(99L), eq(2L), argThat((BackgroundRequestDTO r) ->
                r.getGold() == 0 && r.getEquipment().isEmpty()));
        verify(backgroundService).deleteBackground(1L, 99L, 2L);
    }

    @Test
    void featureRoutesPassThePathSegments() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.CREATED).build())
                .when(backgroundService).addFeature(eq(1L), eq(99L), eq(2L), any());
        doReturn(ResponseEntity.ok().build()).when(backgroundService)
                .editFeature(eq(1L), eq(99L), eq(2L), eq(3L), any());
        doReturn(ResponseEntity.ok().build()).when(backgroundService).removeFeature(eq(1L), eq(99L), eq(2L), eq(3L));
        doReturn(ResponseEntity.status(HttpStatus.CREATED).build())
                .when(backgroundService).addOption(eq(1L), eq(99L), eq(2L), eq(3L), any());
        doReturn(ResponseEntity.status(HttpStatus.CREATED).build())
                .when(backgroundService).addAction(eq(1L), eq(99L), eq(2L), eq(3L), any());
        doReturn(ResponseEntity.status(HttpStatus.CREATED).build())
                .when(backgroundService).addPassive(eq(1L), eq(99L), eq(2L), eq(3L), any());
        doReturn(ResponseEntity.ok().build()).when(backgroundService)
                .removeEffect(eq(1L), eq(99L), eq(2L), eq(3L), eq(4L), eq("CONDITION"), eq(5L));

        String feature = "{\"kind\":\"GRANTED\",\"name\":\"Shelter\",\"description\":\"d\"}";
        mockMvc.perform(post("/api/1/backgrounds/2/features").requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType(MediaType.APPLICATION_JSON).content(feature))
                .andExpect(status().isCreated());
        mockMvc.perform(put("/api/1/backgrounds/2/features/3").requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType(MediaType.APPLICATION_JSON).content(feature))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/1/backgrounds/2/features/3").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/1/backgrounds/2/features/3/options").requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Coin\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/1/backgrounds/2/features/3/actions").requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Pray\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/1/backgrounds/2/features/3/passives").requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Faith\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(delete("/api/1/backgrounds/2/features/3/passives/4/effects/CONDITION/5")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk());

        verify(backgroundService).addFeature(eq(1L), eq(99L), eq(2L), argThat(r -> r.getName().equals("Shelter")));
        verify(backgroundService).removeEffect(1L, 99L, 2L, 3L, 4L, "CONDITION", 5L);
    }

    @Test
    void thereIsNoNestedSelectionRoute() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);

        mockMvc.perform(post("/api/1/backgrounds/2/features/3/selections").requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"kind\":\"CHOICE\",\"name\":\"X\",\"description\":\"d\"}"))
                .andExpect(status().is4xxClientError());
    }
}
