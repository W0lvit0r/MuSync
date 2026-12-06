package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.RegainAt;

// Body of POST .../rest. restType NEVER (or unset) is not a valid rest --
// see CharacterUseStateService.rest. No @AllArgsConstructor -- task-2-brief.md
// asks for setter-only construction here, not a positional constructor.
@Getter
@Setter
@NoArgsConstructor
public class RestRequestDTO {
    private RegainAt restType;
}
