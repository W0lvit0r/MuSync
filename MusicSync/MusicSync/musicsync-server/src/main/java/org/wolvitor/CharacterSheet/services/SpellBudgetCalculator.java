package org.wolvitor.CharacterSheet.services;

import org.springframework.stereotype.Service;
import org.wolvitor.CharacterSheet.derived.DerivedSheet;
import org.wolvitor.CharacterSheet.derived.SpellcastingAbilities;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;
import org.wolvitor.dtos.CharacterSheet.SpellBudgetDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.PreparedFormula;
import org.wolvitor.Classes.entities.CharacterClass;

// Two mechanisms, keyed by class:
//   - Prepared casters compute their count (ability modifier + an
//     effective class level, minimum 1) and have no spellsKnown row.
//   - Known casters read spellsKnown straight from the seeded table.
// Both read cantripsKnown from the table.
//
// Budgets are PER CLASS and never merged: a Cleric 3 / Wizard 3 has two
// independent budgets, and the view shows them separately.
@Service
public class SpellBudgetCalculator {

    // The ONE rule for how a class prepares its spells, shared by `calculate`
    // and the editor catalogue so the two cannot drift. Keyed on the SRD class
    // the class follows (its own source key, or the one it replaces), not on
    // its display name: "Cleric (Homebrew)" replacing Cleric prepares like a
    // Cleric.
    //   - Half your paladin level, rounded DOWN -- note this is NOT the
    //     rounding SpellSlotCalculator uses for a single-class paladin's
    //     slots. Two different rules for two different quantities; do not
    //     unify them.
    //   - Artificer: half level, rounded up.
    public static PreparedFormula formulaOf(CharacterClass cls) {
        String rulesKey = cls == null ? null : cls.rulesKey();
        if (rulesKey == null) {
            return PreparedFormula.NONE;
        }
        return switch (rulesKey) {
            case "cleric", "druid", "wizard" -> PreparedFormula.LEVEL;
            case "paladin" -> PreparedFormula.HALF_DOWN;
            case "artificer" -> PreparedFormula.HALF_UP;
            default -> PreparedFormula.NONE;
        };
    }

    public SpellBudgetDTO calculate(DerivedSheet sheet, Class classEntry, ClassSpellBudget budgetRow) {
        Integer cantrips = budgetRow == null ? null : budgetRow.getCantripsKnown();
        PreparedFormula formula = formulaOf(classEntry.getLinkedClass());

        if (formula == PreparedFormula.NONE) {
            return new SpellBudgetDTO(cantrips, budgetRow == null ? null : budgetRow.getSpellsKnown(), false);
        }

        // A fully custom homebrew class never reaches the formula branch (it
        // has no rules key), so an unknown budget stays unknown rather than
        // becoming a guess.
        Integer modifier = abilityModifier(sheet, SpellcastingAbilities.of(classEntry));
        Integer level = classEntry.getLevel();
        if (modifier == null || level == null) {
            return new SpellBudgetDTO(cantrips, null, true);
        }

        int effectiveLevel = switch (formula) {
            case HALF_DOWN -> Math.floorDiv(level, 2);
            case HALF_UP -> (level + 1) / 2;
            default -> level;
        };
        return new SpellBudgetDTO(cantrips, Math.max(1, modifier + effectiveLevel), true);
    }

    // No sheet (ClassSpellRules.tableLimits: the tables alone) is a missing
    // modifier like any other: the formula's count stays unknown.
    private Integer abilityModifier(DerivedSheet sheet, Ability ability) {
        return ability == null || sheet == null ? null : sheet.abilityModifier(ability);
    }
}
