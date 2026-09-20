package org.wolvitor.CharacterSheet.services;

import org.springframework.stereotype.Service;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.SpellClass;
import org.wolvitor.CharacterSheet.utils.CharacterMath;
import org.wolvitor.dtos.CharacterSheet.SpellcastingValuesDTO;
import org.wolvitor.enums.Ability;

// Stateless derived-value calculator, same shape as SavingThrowCalculator
// and SkillCalculator -- no repositories, plain-JUnit testable.
//
// SpellClass already stores a spellSaveDC and spellAttackBonus parsed
// from the imported character PDF. Those are kept as the fallback rather
// than deleted: a character whose sheet has an ability score we could not
// parse still has real numbers from the PDF, and showing those beats
// showing nothing.
@Service
public class SpellcastingCalculator {

    public SpellcastingValuesDTO calculate(Character character, SpellClass spellClass) {
        Integer imported = spellClass == null ? null : spellClass.getSpellSaveDC();
        Integer importedAttack = spellClass == null ? null : spellClass.getSpellAttackBonus();

        Ability ability = spellClass == null ? null : spellClass.getSpellcastingAbility();
        Integer score = abilityScore(character, ability);
        Integer proficiencyBonus = character.getProficiencyBonus();

        if (ability == null || score == null || proficiencyBonus == null) {
            return new SpellcastingValuesDTO(imported, importedAttack, false);
        }

        int modifier = CharacterMath.abilityModifier(score);
        return new SpellcastingValuesDTO(8 + proficiencyBonus + modifier, proficiencyBonus + modifier, true);
    }

    private Integer abilityScore(Character character, Ability ability) {
        if (ability == null) {
            return null;
        }
        return switch (ability) {
            case STR -> character.getStrength();
            case DEX -> character.getDexterity();
            case CON -> character.getConstitution();
            case INT -> character.getIntelligence();
            case WIS -> character.getWisdom();
            case CHA -> character.getCharisma();
        };
    }
}
