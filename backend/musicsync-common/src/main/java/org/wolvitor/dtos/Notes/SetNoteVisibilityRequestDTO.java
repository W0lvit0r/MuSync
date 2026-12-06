package org.wolvitor.dtos.Notes;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.NoteVisibility;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class SetNoteVisibilityRequestDTO {
    private NoteVisibility visibility;
}
