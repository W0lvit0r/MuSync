package org.wolvitor.Notes.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.regex.Pattern;

// Deliberately NOT under /api/** -- WebConfig's JwtInterceptor is only
// registered for /api/**, so this route is unauthenticated by
// construction. That's required, not an oversight: the frontend renders
// these as plain <img src="..."> elements, which browsers fetch with no
// custom Authorization header. Security instead comes from `filename`
// being an unguessable UUID (see NoteImageStorageService) -- unenumerable,
// though not access-controlled per viewer once known, an accepted
// trade-off documented in this feature's design doc.
@RestController
public class NoteImageController {

    // Matches exactly what NoteImageStorageService generates: a UUID
    // (36 chars incl. hyphens) plus one of the four allowed extensions.
    // Checked before any filesystem access -- rejects anything containing
    // "/" or ".." outright, so a crafted {filename} path segment can never
    // reach Paths.get(...) with attacker-controlled traversal content.
    private static final Pattern FILENAME_PATTERN =
            Pattern.compile("^[0-9a-fA-F-]{36}\\.(jpg|png|gif|webp)$");

    private final String notesImageDir;

    public NoteImageController(@Value("${musicsync.notes-image-dir}") String notesImageDir) {
        this.notesImageDir = notesImageDir;
    }

    @GetMapping("/notes-images/{filename}")
    public ResponseEntity<Resource> getImage(@PathVariable String filename) throws IOException {
        if (!FILENAME_PATTERN.matcher(filename).matches()) {
            return ResponseEntity.notFound().build();
        }

        Path path = Paths.get(notesImageDir, filename);
        UrlResource resource = new UrlResource(path.toUri());
        if (!resource.exists()) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok()
                .contentType(MediaTypeFactory.getMediaType(resource)
                        .orElse(MediaType.APPLICATION_OCTET_STREAM))
                .contentLength(resource.contentLength())
                .body(resource);
    }
}
