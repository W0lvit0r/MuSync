package org.wolvitor.Notes.controller;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.wolvitor.Notes.services.NoteImageStorageService;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class NoteImageControllerTest {

    @TempDir
    Path tempDir;

    private static final String VALID_FILENAME = "abc12345-0000-0000-0000-000000000000.png";

    private NoteImageController controller() {
        return new NoteImageController(tempDir.toString());
    }

    @Test
    void streamsAnExistingImageWithTheCorrectContentType() throws IOException {
        Files.writeString(tempDir.resolve(VALID_FILENAME), "fake-bytes");

        ResponseEntity<Resource> response = controller().getImage(VALID_FILENAME);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.IMAGE_PNG);
        assertThat(response.getHeaders().getFirst("X-Content-Type-Options")).isEqualTo("nosniff");
    }

    @Test
    void returns404ForAWellFormedButMissingFilename() throws IOException {
        ResponseEntity<Resource> response = controller().getImage(VALID_FILENAME);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void returns404ForAPathTraversalShapedFilenameWithoutTouchingTheFilesystem() throws IOException {
        ResponseEntity<Resource> response = controller().getImage("../../etc/passwd");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void returns404ForAFilenameWithADisallowedExtension() throws IOException {
        String filename = "abc12345-0000-0000-0000-000000000000.exe";
        Files.writeString(tempDir.resolve(filename), "fake-bytes");

        ResponseEntity<Resource> response = controller().getImage(filename);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // Locks the Task 1 <-> Task 3 coupling: NoteImageStorageService and
    // NoteImageController were written independently (one generates
    // filenames, the other validates them by regex before serving), and
    // nothing else proves they actually agree on the same set of allowed
    // extensions. This test generates a real filename through the storage
    // service for each of its four allowed content types and confirms the
    // controller's regex accepts and serves every one of them.
    @Test
    void everyExtensionNoteImageStorageServiceCanProduceIsAcceptedByNoteImageControllersRegex() throws Exception {
        String urlPrefix = "https://cdn.test/notes-images/";
        NoteImageStorageService storageService = new NoteImageStorageService(tempDir.toString(), urlPrefix);
        NoteImageController controller = controller();

        record Case(String contentType, String originalFilename) {
        }
        Case[] cases = {
                new Case("image/jpeg", "a.jpg"),
                new Case("image/png", "a.png"),
                new Case("image/gif", "a.gif"),
                new Case("image/webp", "a.webp"),
        };

        for (Case c : cases) {
            MockMultipartFile file = new MockMultipartFile("file", c.originalFilename(), c.contentType(), "bytes".getBytes());
            String url = storageService.store(file);
            String filename = url.substring(urlPrefix.length());

            ResponseEntity<Resource> response = controller.getImage(filename);

            assertThat(response.getStatusCode())
                    .as("controller should accept a filename generated for %s", c.contentType())
                    .isEqualTo(HttpStatus.OK);
        }
    }
}
