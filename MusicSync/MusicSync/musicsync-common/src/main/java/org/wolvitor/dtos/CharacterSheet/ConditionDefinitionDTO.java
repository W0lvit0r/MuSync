package org.wolvitor.dtos.CharacterSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Conditions;

// Global reference data: every condition's display name and rules text
// (MUSYNC-257). Includes EXHAUSTION -- this is the vocabulary, not the
// character-scoped view, which filters it.
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ConditionDefinitionDTO {

    private Conditions condition;
    private String label;
    private String description;
}
