package org.wolvitor.dtos.CharacterSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class SpellcastingValuesDTO {
    // Nullable on purpose: a character imported from a PDF that carried
    // neither a calculable ability nor a stored value has no number to
    // show, and the view renders nothing rather than a misleading 0.
    private Integer saveDC;
    private Integer attackBonus;
    // True when these came from the formula, false when they are the
    // PDF-imported fallback. Surfaced so a DM can tell the two apart.
    private boolean calculated;
}
