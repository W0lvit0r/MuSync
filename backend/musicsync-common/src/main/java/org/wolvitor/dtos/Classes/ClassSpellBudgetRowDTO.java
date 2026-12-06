package org.wolvitor.dtos.Classes;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// One row of ClassDTO.budgets: how many cantrips/spells a class knows at a
// given class level, mirroring ClassSpellBudget on the wire.
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class ClassSpellBudgetRowDTO {
    private Integer classLevel;
    private Integer cantripsKnown;
    private Integer spellsKnown;
}
