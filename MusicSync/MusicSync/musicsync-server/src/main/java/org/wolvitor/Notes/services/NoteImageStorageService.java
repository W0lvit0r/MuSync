package org.wolvitor.Notes.services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;

@Service
public class NoteImageStorageService {

    private static final long MAX_BYTES = 5L * 1024 * 1024;

    // The only source of truth for what's a valid upload and what
    // extension it gets on disk. Deliberately not derived from the
    // client's own filename -- trusting a client-supplied extension (or
    // even just echoing it back) opens the door to path-traversal /
    // double-extension tricks (e.g. "../../evil.sh.png"); the generated
    // name is always exactly "<uuid>." + one of these four fixed strings.
    private static final Map<String, String> ALLOWED_CONTENT_TYPES = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/gif", "gif",
            "image/webp", "webp"
    );

    private final String notesImageDir;
    private final String notesImageUrlPrefix;

    public NoteImageStorageService(
            @Value("${musicsync.notes-image-dir}") String notesImageDir,
            @Value("${musicsync.notes-image-url-prefix}") String notesImageUrlPrefix) {
        this.notesImageDir = notesImageDir;
        this.notesImageUrlPrefix = notesImageUrlPrefix;
    }

    public String store(MultipartFile file) throws IOException {
        if (file.getSize() > MAX_BYTES) {
            throw new InvalidImageException("Image is larger than 5MB.");
        }
        String ext = ALLOWED_CONTENT_TYPES.get(file.getContentType());
        if (ext == null) {
            throw new InvalidImageException("Unsupported file type: " + file.getContentType());
        }

        String filename = UUID.randomUUID() + "." + ext;
        Path dir = Path.of(notesImageDir);
        // No bootstrap script pre-creates this directory (unlike
        // music/ambience/soundboard, which bootstrap_audio.sh sets up at
        // container start) -- create it lazily on first upload instead.
        Files.createDirectories(dir);
        file.transferTo(dir.resolve(filename));

        return notesImageUrlPrefix + filename;
    }
}
