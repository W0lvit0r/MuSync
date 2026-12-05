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
import org.wolvitor.Classes.services.FeatService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.Feats.FeatDTO;
import org.wolvitor.dtos.Feats.FeatRequestDTO;
import org.wolvitor.enums.FeatPrerequisiteType;
import org.wolvitor.enums.SelectionType;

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

@WebMvcTest(FeatController.class)
class FeatControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private FeatService featService;
    @MockitoBean private JwtInterceptor jwtInterceptor;

    @Test
    void theListMarksGlobalFeats() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        FeatDTO dto = new FeatDTO(1L, null, true, "Alert", null, false, List.of(), List.of());
        doReturn(ResponseEntity.ok(List.of(dto))).when(featService).listFeats(eq(1L), eq(99L));

        mockMvc.perform(get("/api/1/feats").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Alert"))
                .andExpect(jsonPath("$[0].global").value(true))
                .andExpect(jsonPath("$[0].repeatable").value(false));

        verify(featService).listFeats(1L, 99L);
    }

    @Test
    void createPassesTheBody() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.CREATED).build())
                .when(featService).createFeat(eq(1L), eq(99L), any());

        mockMvc.perform(post("/api/1/feats").requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Storm Dancer\",\"repeatable\":true,"
                                + "\"prerequisites\":[{\"type\":\"MIN_LEVEL\",\"value\":4}]}"))
                .andExpect(status().isCreated());

        verify(featService).createFeat(eq(1L), eq(99L), argThat(r -> r.getName().equals("Storm Dancer")
                && Boolean.TRUE.equals(r.getRepeatable())
                && r.getPrerequisites().get(0).getType() == FeatPrerequisiteType.MIN_LEVEL
                && r.getPrerequisites().get(0).getValue() == 4));
    }

    @Test
    void updateAndDeleteUseTheFeatId() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok().build()).when(featService).updateFeat(eq(1L), eq(99L), eq(2L), any());
        doReturn(ResponseEntity.ok().build()).when(featService).deleteFeat(eq(1L), eq(99L), eq(2L));

        mockMvc.perform(put("/api/1/feats/2").requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Storm Dancer\",\"repeatable\":false,\"prerequisites\":[]}"))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/1/feats/2").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk());

        verify(featService).updateFeat(eq(1L), eq(99L), eq(2L), argThat((FeatRequestDTO r) ->
                r.getName().equals("Storm Dancer") && Boolean.FALSE.equals(r.getRepeatable())
                        && r.getPrerequisites().isEmpty()));
        verify(featService).deleteFeat(1L, 99L, 2L);
    }

    @Test
    void getFeatUsesTheFeatId() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        FeatDTO dto = new FeatDTO(2L, 1L, false, "Storm Dancer (Nox)", null, false, List.of(), List.of());
        doReturn(ResponseEntity.ok(dto)).when(featService).getFeat(eq(1L), eq(99L), eq(2L));

        mockMvc.perform(get("/api/1/feats/2").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Storm Dancer (Nox)"));

        verify(featService).getFeat(1L, 99L, 2L);
    }

    @Test
    void addSelectionPassesTheOptionIdAndTheSelectionFields() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.CREATED).build())
                .when(featService).addSelection(eq(1L), eq(99L), eq(2L), eq(3L), any());

        mockMvc.perform(post("/api/1/feats/2/features/3/selections").requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"kind\":\"CHOICE\",\"name\":\"Cantrips\",\"description\":\"d\","
                                + "\"selectionType\":\"SPELLS\",\"spellLevel\":0,\"spellClassId\":7,"
                                + "\"pickCounts\":[{\"level\":1,\"picks\":2}]}"))
                .andExpect(status().isCreated());

        verify(featService).addSelection(eq(1L), eq(99L), eq(2L), eq(3L), argThat(r ->
                r.getSelectionType() == SelectionType.SPELLS && r.getSpellLevel() == 0 && r.getSpellClassId() == 7L));
    }

    @Test
    void featureEffectRoutesPassThePathSegments() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok().build()).when(featService)
                .removeEffect(eq(1L), eq(99L), eq(2L), eq(3L), eq(4L), eq("CONDITION"), eq(5L));

        mockMvc.perform(delete("/api/1/feats/2/features/3/passives/4/effects/CONDITION/5").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk());

        verify(featService).removeEffect(1L, 99L, 2L, 3L, 4L, "CONDITION", 5L);
    }
}
