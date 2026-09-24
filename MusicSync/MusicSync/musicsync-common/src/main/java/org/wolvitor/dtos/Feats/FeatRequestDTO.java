package org.wolvitor.dtos.Feats;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

// POST and PUT /feats. On POST a missing repeatable means false and missing
// prerequisites mean none. PUT is a full replace: prerequisites (D22) and
// repeatable (A7) are required, [] for no prerequisites.
@Getter
@Setter
@NoArgsConstructor
public class FeatRequestDTO {
    private String name;
    private String description;
    private Boolean repeatable;
    private List<FeatPrerequisiteRequestDTO> prerequisites;
}
