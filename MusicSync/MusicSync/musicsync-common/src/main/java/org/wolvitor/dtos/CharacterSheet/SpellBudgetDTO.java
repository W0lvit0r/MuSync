package org.wolvitor.dtos.CharacterSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class SpellBudgetDTO {
    // Null means "unknown" -- no seeded budget row for this class -- never
    // a guessed zero. See ClassSpellBudget for why cantripsKnown can be a
    // real 0 (Paladin/Ranger) but is otherwise null only when unseeded.
    private Integer maxCantrips;
    // Null when the class is unseeded, or when a prepared caster's ability
    // modifier can't be computed (missing ability score).
    private Integer maxSpells;
    // True for formula classes (label "Prepared"); false for table classes
    // ("Known").
    private boolean prepared;
}
