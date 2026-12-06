package org.wolvitor.dtos.CharacterSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// One class level of a casting class's (or casting subclass's) spell numbers.
// cantrips/spells are null when unknown; spells is also null for a class that
// computes its count (PreparedFormula other than NONE).
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CatalogSpellLimitDTO {
    private int level;
    private Integer cantrips;
    private Integer spells;
    private int maxSpellLevel;
}
