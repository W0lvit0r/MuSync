package org.wolvitor.CharacterSheet.services;

import org.springframework.stereotype.Service;
import org.wolvitor.CharacterSheet.derived.DerivedSheet;
import org.wolvitor.CharacterSheet.derived.Derived;
import org.wolvitor.CharacterSheet.derived.SpellcastingAbilities;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.SpellClass;
import org.wolvitor.dtos.CharacterSheet.SpellcastingValuesDTO;
import org.wolvitor.enums.Ability;

// Stateless derived-value calculator, same shape as SheetCalculator
// -- no repositories, plain-JUnit testable.
//
// The ability comes from the class entry (SpellcastingAbilities), the score
// and proficiency bonus from the DerivedSheet, so a natively created
// character casts correctly with no imported SpellClass row.
//
// SpellClass still stores a spellSaveDC and spellAttackBonus parsed from the
// imported character PDF. Those are kept as the fallback rather than
// deleted: a character whose sheet has no castable ability or score still
// has real numbers from the PDF, and showing those beats showing nothing.
@Service
public class SpellcastingCalculator {

    public SpellcastingValuesDTO calculate(DerivedSheet sheet, Class entry) {
        Ability ability = SpellcastingAbilities.of(entry);
        Derived score = ability == null ? null : sheet.abilityScores().get(ability);

        if (ability == null || score == null) {
            SpellClass imported = entry == null || entry.getSpellcasting().isEmpty()
                    ? null : entry.getSpellcasting().get(0);
            return new SpellcastingValuesDTO(
                    imported == null ? null : imported.getSpellSaveDC(),
                    imported == null ? null : imported.getSpellAttackBonus(),
                    false);
        }

        int proficiencyBonus = sheet.proficiencyBonus().value();
        int modifier = sheet.abilityModifier(ability);
        return new SpellcastingValuesDTO(8 + proficiencyBonus + modifier, proficiencyBonus + modifier, true);
    }
}
