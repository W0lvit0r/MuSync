package org.wolvitor.dtos.Notes;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Partial update: a null title or content means "leave this field
// unchanged". At least one of the two must be non-null.
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class UpdateNotePageRequestDTO {
    private String title;
    private String content;
}
