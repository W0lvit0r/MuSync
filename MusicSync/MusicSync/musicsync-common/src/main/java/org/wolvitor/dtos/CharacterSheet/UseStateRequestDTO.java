package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Body of PUT .../use-state: exactly one of featureId/spellEffectId must be
// set (validated in CharacterUseStateService); characterFeatId scopes a
// repeatable feat's per-copy counter (a null characterFeatId is the
// class/species/feat-shared row). No @AllArgsConstructor -- task-2-brief.md
// asks for setter-only construction here, not a positional constructor.
@Getter
@Setter
@NoArgsConstructor
public class UseStateRequestDTO {
    private Long featureId;
    private Long spellEffectId;
    private Long characterFeatId;
    private Integer used;
}
