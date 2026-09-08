package org.wolvitor.Notes.services;

// Unchecked: a bad upload (wrong size/type) is a normal, expected client
// error, not a failure NotePageService needs to declare in its own throws
// clause -- it's caught explicitly and turned into a 400, the same way
// every other validation failure in NotePageService returns a
// ResponseEntity rather than throwing.
public class InvalidImageException extends RuntimeException {
    public InvalidImageException(String message) {
        super(message);
    }
}
