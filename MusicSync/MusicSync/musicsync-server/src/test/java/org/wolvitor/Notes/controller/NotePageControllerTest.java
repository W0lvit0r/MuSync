package org.wolvitor.Notes.controller;

import org.wolvitor.common.auth.AuthContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MultipartFile;
import org.wolvitor.Notes.services.NotePageService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.Notes.CreateNotePageRequestDTO;
import org.wolvitor.dtos.Notes.MoveNotePageRequestDTO;
import org.wolvitor.dtos.Notes.NotePageDTO;
import org.wolvitor.dtos.Notes.SetNoteVisibilityRequestDTO;
import org.wolvitor.dtos.Notes.UpdateNotePageRequestDTO;
import org.wolvitor.dtos.Notes.UploadNoteImageResponseDTO;
import org.wolvitor.enums.NoteVisibility;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NotePageController.class)
class NotePageControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private NotePageService notePageService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    @Test
    void getTreeReturnsForest() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        NotePageDTO root = new NotePageDTO(1L, 5L, "Root", "content", null, 0, NoteVisibility.PRIVATE, List.of());
        doReturn(ResponseEntity.ok(List.of(root))).when(notePageService).getTree(eq(1L), eq(5L), eq("personal"));

        mockMvc.perform(get("/api/1/notes").requestAttr(AuthContext.CURRENT_USER_ID, 5L).param("scope", "personal"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].title").value("Root"));
    }

    @Test
    void getTreeMissingScopeIsBadRequest() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);

        mockMvc.perform(get("/api/1/notes").requestAttr(AuthContext.CURRENT_USER_ID, 5L))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createPageReturnsCreatedPage() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        CreateNotePageRequestDTO request = new CreateNotePageRequestDTO("New Page", null);
        NotePageDTO created = new NotePageDTO(3L, 5L, "New Page", "", null, 0, NoteVisibility.PRIVATE, List.of());
        doReturn(ResponseEntity.status(HttpStatus.CREATED).body(created))
                .when(notePageService).createPage(eq(1L), eq(5L), any(CreateNotePageRequestDTO.class));

        mockMvc.perform(post("/api/1/notes")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 5L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.title").value("New Page"));
    }

    @Test
    void createPageReturnsBadRequestFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.badRequest().body(Map.of("message", "title is required")))
                .when(notePageService).createPage(eq(1L), eq(5L), any(CreateNotePageRequestDTO.class));

        mockMvc.perform(post("/api/1/notes")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 5L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateNotePageRequestDTO(null, null))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updatePageReturnsUpdatedPage() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        UpdateNotePageRequestDTO request = new UpdateNotePageRequestDTO("Renamed", null);
        NotePageDTO updated = new NotePageDTO(2L, 5L, "Renamed", "content", null, 0, NoteVisibility.PRIVATE, List.of());
        doReturn(ResponseEntity.ok(updated))
                .when(notePageService).updatePage(eq(1L), eq(5L), eq(2L), any(UpdateNotePageRequestDTO.class));

        mockMvc.perform(put("/api/1/notes/2")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 5L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Renamed"));
    }

    @Test
    void updatePageReturnsForbiddenFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "nope")))
                .when(notePageService).updatePage(eq(1L), eq(6L), eq(2L), any(UpdateNotePageRequestDTO.class));

        mockMvc.perform(put("/api/1/notes/2")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 6L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateNotePageRequestDTO("x", null))))
                .andExpect(status().isForbidden());
    }

    @Test
    void movePageReturnsMovedPage() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        MoveNotePageRequestDTO request = new MoveNotePageRequestDTO(9L, 0);
        NotePageDTO moved = new NotePageDTO(2L, 5L, "Title", "content", 9L, 0, NoteVisibility.PRIVATE, List.of());
        doReturn(ResponseEntity.ok(moved))
                .when(notePageService).movePage(eq(1L), eq(5L), eq(2L), any(MoveNotePageRequestDTO.class));

        mockMvc.perform(put("/api/1/notes/2/move")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 5L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parentPageId").value(9));
    }

    @Test
    void movePageReturnsConflictFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "cannot nest a public page under a private page")))
                .when(notePageService).movePage(eq(1L), eq(5L), eq(2L), any(MoveNotePageRequestDTO.class));

        mockMvc.perform(put("/api/1/notes/2/move")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 5L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new MoveNotePageRequestDTO(9L, 0))))
                .andExpect(status().isConflict());
    }

    @Test
    void setVisibilityReturnsUpdatedPage() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        SetNoteVisibilityRequestDTO request = new SetNoteVisibilityRequestDTO(NoteVisibility.PUBLIC);
        NotePageDTO updated = new NotePageDTO(2L, 5L, "Title", "content", null, 0, NoteVisibility.PUBLIC, List.of());
        doReturn(ResponseEntity.ok(updated))
                .when(notePageService).setVisibility(eq(1L), eq(5L), eq(2L), any(SetNoteVisibilityRequestDTO.class));

        mockMvc.perform(put("/api/1/notes/2/visibility")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 5L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.visibility").value("PUBLIC"));
    }

    @Test
    void deletePageReturnsNoContent() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.noContent().build()).when(notePageService).deletePage(eq(1L), eq(5L), eq(2L));

        mockMvc.perform(delete("/api/1/notes/2").requestAttr(AuthContext.CURRENT_USER_ID, 5L))
                .andExpect(status().isNoContent());
    }

    @Test
    void deletePageReturnsForbiddenFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "nope")))
                .when(notePageService).deletePage(eq(1L), eq(6L), eq(2L));

        mockMvc.perform(delete("/api/1/notes/2").requestAttr(AuthContext.CURRENT_USER_ID, 6L))
                .andExpect(status().isForbidden());
    }

    @Test
    void uploadImageReturnsCreatedUrl() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.CREATED)
                .body(new UploadNoteImageResponseDTO("https://cdn.test/notes-images/abc.png")))
                .when(notePageService).uploadImage(eq(1L), eq(5L), eq(2L), any(MultipartFile.class));

        MockMultipartFile file = new MockMultipartFile("file", "screenshot.png", "image/png", "fake-bytes".getBytes());

        mockMvc.perform(multipart("/api/1/notes/2/images").file(file).requestAttr(AuthContext.CURRENT_USER_ID, 5L))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.url").value("https://cdn.test/notes-images/abc.png"));
    }

    @Test
    void uploadImageReturnsBadRequestFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.badRequest().body(Map.of("message", "Image is larger than 5MB.")))
                .when(notePageService).uploadImage(eq(1L), eq(5L), eq(2L), any(MultipartFile.class));

        MockMultipartFile file = new MockMultipartFile("file", "big.png", "image/png", "fake-bytes".getBytes());

        mockMvc.perform(multipart("/api/1/notes/2/images").file(file).requestAttr(AuthContext.CURRENT_USER_ID, 5L))
                .andExpect(status().isBadRequest());
    }
}
