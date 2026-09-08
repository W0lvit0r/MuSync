package org.wolvitor.Notes.controller;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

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
}
