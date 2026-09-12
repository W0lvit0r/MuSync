package org.wolvitor.CharacterSheet.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MultipartFile;
import org.wolvitor.CharacterSheet.services.CharacterService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.CharacterSheet.CharacterDTO;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CharacterController.class)
class CharacterControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CharacterService characterService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    @Test
    void importCharacterReturnsCreatedDto() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        CharacterDTO dto = new CharacterDTO();
        dto.setName("Gordon Tumbleweed");
        doReturn(ResponseEntity.status(HttpStatus.CREATED).body(dto))
                .when(characterService).importCharacter(eq(1L), eq(5L), any(MultipartFile.class));

        MockMultipartFile file = new MockMultipartFile("file", "sheet.pdf", "application/pdf", "bytes".getBytes());

        mockMvc.perform(multipart("/api/1/characters").file(file).param("userId", "5"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Gordon Tumbleweed"));
    }

    @Test
    void importCharacterReturnsNotFoundFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.notFound().build())
                .when(characterService).importCharacter(eq(1L), eq(5L), any(MultipartFile.class));

        MockMultipartFile file = new MockMultipartFile("file", "sheet.pdf", "application/pdf", "bytes".getBytes());

        mockMvc.perform(multipart("/api/1/characters").file(file).param("userId", "5"))
                .andExpect(status().isNotFound());
    }
}
