package org.wolvitor.CharacterSheet.services;

import org.springframework.stereotype.Service;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;
import org.wolvitor.CharacterSheet.utils.CharacterMath;
import org.wolvitor.dtos.CharacterSheet.SpellBudgetDTO;
import org.wolvitor.enums.Ability;

import java.util.Set;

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

    private static final Set<String> PREPARED_CASTERS =
            Set.of("cleric", "druid", "wizard", "paladin", "artificer");

    public SpellBudgetDTO calculate(Character character, Class classEntry, ClassSpellBudget budgetRow) {
        Integer cantrips = budgetRow == null ? null : budgetRow.getCantripsKnown();
        // Keyed on the SRD class the linked class follows (its own source
        // key, or the one it replaces), not on its display name: "Cleric
        // (Homebrew)" replacing Cleric prepares like a Cleric.
        String rulesKey = classEntry.getLinkedClass() == null ? null : classEntry.getLinkedClass().rulesKey();
        boolean prepared = rulesKey != null && PREPARED_CASTERS.contains(rulesKey);

        if (!prepared) {
            return new SpellBudgetDTO(cantrips, budgetRow == null ? null : budgetRow.getSpellsKnown(), false);
        }

        // A fully custom homebrew class never reaches the formula branch (it
        // has no rules key), so an unknown budget stays unknown rather than
        // becoming a guess.
        Integer modifier = abilityModifier(character, castingAbility(classEntry));
        Integer level = classEntry.getLevel();
        if (modifier == null || level == null) {
            return new SpellBudgetDTO(cantrips, null, true);
        }

        int effectiveLevel = switch (rulesKey) {
            // Half your paladin level, rounded DOWN -- note this is NOT
            // the rounding SpellSlotCalculator uses for a single-class
            // paladin's slots. Two different rules for two different
            // quantities; do not unify them.
            case "paladin" -> Math.floorDiv(level, 2);
            case "artificer" -> (level + 1) / 2;   // half level, rounded up
            default -> level;
        };
        return new SpellBudgetDTO(cantrips, Math.max(1, modifier + effectiveLevel), true);
    }

    private Ability castingAbility(Class classEntry) {
        return classEntry.getSpellcasting().isEmpty()
                ? null
                : classEntry.getSpellcasting().get(0).getSpellcastingAbility();
    }

    private Integer abilityModifier(Character character, Ability ability) {
        if (ability == null) {
            return null;
        }
        Integer score = switch (ability) {
            case STR -> character.getStrength();
            case DEX -> character.getDexterity();
            case CON -> character.getConstitution();
            case INT -> character.getIntelligence();
            case WIS -> character.getWisdom();
            case CHA -> character.getCharisma();
        };
        return score == null ? null : CharacterMath.abilityModifier(score);
    }
}
