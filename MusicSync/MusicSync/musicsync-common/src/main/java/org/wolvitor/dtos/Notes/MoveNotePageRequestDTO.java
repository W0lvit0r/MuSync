package org.wolvitor.dtos.Notes;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// newParentPageId null means "move to top level". newPosition is the
// requested index among the new siblings (clamped server-side if out of
// range).
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class MoveNotePageRequestDTO {
    private Long newParentPageId;
    private Integer newPosition;
}
