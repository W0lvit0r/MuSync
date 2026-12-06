package org.wolvitor.enums;

// A note page's sharing state. PUBLIC pages are visible to the whole party
// under Party-Notes; PRIVATE pages are visible only to their owner. Invariant
// enforced by NotePageService in both directions: a page can only be PUBLIC
// if its parent (when it has one) is also PUBLIC.
public enum NoteVisibility {
    PRIVATE, PUBLIC
}
