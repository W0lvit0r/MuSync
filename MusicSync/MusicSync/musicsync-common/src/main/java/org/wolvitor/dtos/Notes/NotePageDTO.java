package org.wolvitor.dtos.Notes;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.NoteVisibility;

import java.util.List;

// A tree node. `children` is only populated by the tree endpoint - the
// create/update/move/visibility endpoints return a page with an empty
// children list since they act on a single node.
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class NotePageDTO {
    private Long id;
    private Long ownerId;
    private String title;
    private String content;
    private Long parentPageId;
    private Integer position;
    private NoteVisibility visibility;
    private List<NotePageDTO> children;
}
