package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Body of PUT .../use-state: exactly one of featureId/spellEffectId/
// characterPickId/characterFeatPickId must be set (validated in
// CharacterUseStateService); characterFeatId scopes a
// repeatable feat's per-copy counter. A null characterFeatId is the
// class/subclass/species-shared row -- a FEAT-owned counter always carries
// its owning CharacterFeat's id, even for a non-repeatable feat, so two
// same-named feats on different characters (or two copies of one repeatable
// feat) never share a row. No @AllArgsConstructor -- task-2-brief.md asks
// for setter-only construction here, not a positional constructor.
@Getter
@Setter
@NoArgsConstructor
public class UseStateRequestDTO {
    private Long featureId;
    private Long spellEffectId;
    private Long characterFeatId;
    // B3a P4: the counter of a picked spell, owned by the pick itself (as the
    // granted row names it). characterFeatId is not read with either.
    private Long characterPickId;
    private Long characterFeatPickId;
    private Integer used;
}
