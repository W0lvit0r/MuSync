package org.wolvitor.Notes.controller;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

// MockMvc's multipart test support does not enforce
// spring.servlet.multipart.max-file-size -- it attaches already-parsed
// MockMultipartFile parts directly, bypassing the real servlet-container
// multipart parsing where that limit is actually checked, so
// MaxUploadSizeExceededException can never be triggered through a
// @WebMvcTest request path (verified directly: a @WebMvcTest attempt at
// this test always returns 200, regardless of configured limit or file
// size). Testing this @ExceptionHandler method directly, with no Spring
// context, tests the only thing that actually needs verifying here --
// Spring's own mechanism for routing a thrown exception to a matching
// @RestControllerAdvice is framework behavior, not something this app
// needs to re-test.
class NoteImageExceptionHandlerTest {

    @Test
    void mapsMaxUploadSizeExceededToA400WithTheStandardMessageBody() {
        NoteImageExceptionHandler handler = new NoteImageExceptionHandler();

        ResponseEntity<Map<String, String>> response =
                handler.handleMaxUploadSizeExceeded(new MaxUploadSizeExceededException(8L * 1024 * 1024));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "Uploaded file exceeds the maximum allowed size."));
    }
}
