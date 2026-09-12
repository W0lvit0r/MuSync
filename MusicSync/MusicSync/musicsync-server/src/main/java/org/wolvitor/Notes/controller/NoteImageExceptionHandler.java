package org.wolvitor.Notes.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.Map;

// Spring's own spring.servlet.multipart.max-file-size (set above the app's
// real 5MB boundary specifically so NoteImageStorageService's own check
// fires first for files 5-8MB) still catches anything larger than THAT
// limit during multipart resolution, before any controller method runs.
// Without this handler, that case would fall through to Spring Boot's
// default error body ({"timestamp","status","error","path"}), breaking
// the {"message": "..."} convention every other error response in this
// API follows. Scoped to this one exception type -- not a general
// exception handler for the whole app.
@RestControllerAdvice
public class NoteImageExceptionHandler {

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, String>> handleMaxUploadSizeExceeded(MaxUploadSizeExceededException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("message", "Uploaded file exceeds the maximum allowed size."));
    }
}
