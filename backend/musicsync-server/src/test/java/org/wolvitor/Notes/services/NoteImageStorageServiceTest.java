package org.wolvitor.Notes.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NoteImageStorageServiceTest {

    @TempDir
    Path tempDir;

    private static final String PREFIX = "https://cdn.test/notes-images/";

    private NoteImageStorageService service() {
        return new NoteImageStorageService(tempDir.toString(), PREFIX);
    }

    @Test
    void storesAValidPngAndReturnsItsUrl() throws IOException {
        MockMultipartFile file = new MockMultipartFile("file", "screenshot.png", "image/png", "fake-bytes".getBytes());

        String url = service().store(file);

        assertThat(url).startsWith(PREFIX);
        assertThat(url).endsWith(".png");
        String filename = url.substring(PREFIX.length());
        assertThat(Files.readString(tempDir.resolve(filename))).isEqualTo("fake-bytes");
    }

    @Test
    void mapsEachAllowedContentTypeToItsOwnExtension() throws IOException {
        assertThat(service().store(new MockMultipartFile("file", "a.jpg", "image/jpeg", "x".getBytes()))).endsWith(".jpg");
        assertThat(service().store(new MockMultipartFile("file", "a.gif", "image/gif", "x".getBytes()))).endsWith(".gif");
        assertThat(service().store(new MockMultipartFile("file", "a.webp", "image/webp", "x".getBytes()))).endsWith(".webp");
    }

    @Test
    void rejectsAFileLargerThan5MbWithoutWritingAnything() {
        byte[] bigBytes = new byte[6 * 1024 * 1024];
        MockMultipartFile file = new MockMultipartFile("file", "big.png", "image/png", bigBytes);

        assertThatThrownBy(() -> service().store(file))
                .isInstanceOf(InvalidImageException.class)
                .hasMessage("Image is larger than 5MB.");
        assertThat(tempDir.toFile().list()).isEmpty();
    }

    @Test
    void rejectsAnUnsupportedContentTypeWithoutWritingAnything() {
        MockMultipartFile file = new MockMultipartFile("file", "doc.pdf", "application/pdf", "fake".getBytes());

        assertThatThrownBy(() -> service().store(file))
                .isInstanceOf(InvalidImageException.class)
                .hasMessage("Unsupported file type: application/pdf");
        assertThat(tempDir.toFile().list()).isEmpty();
    }

    @Test
    void generatesADifferentFilenameForEachUpload() throws IOException {
        String url1 = service().store(new MockMultipartFile("file", "a.png", "image/png", "one".getBytes()));
        String url2 = service().store(new MockMultipartFile("file", "a.png", "image/png", "two".getBytes()));

        assertThat(url1).isNotEqualTo(url2);
    }

    @Test
    void createsTheStorageDirectoryIfItDoesNotExistYet() throws IOException {
        Path missingDir = tempDir.resolve("does-not-exist-yet");
        NoteImageStorageService service = new NoteImageStorageService(missingDir.toString(), PREFIX);

        service.store(new MockMultipartFile("file", "a.png", "image/png", "bytes".getBytes()));

        assertThat(Files.isDirectory(missingDir)).isTrue();
    }
}
