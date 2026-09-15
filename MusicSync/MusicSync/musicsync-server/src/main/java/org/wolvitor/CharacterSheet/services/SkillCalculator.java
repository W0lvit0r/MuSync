package org.wolvitor.CharacterSheet.services;

import org.springframework.stereotype.Service;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.CharacterSheet.utils.CharacterMath;
import org.wolvitor.Modifications.engine.ModificationCalculator;
import org.wolvitor.enums.Ability;

import java.util.Map;
import java.util.function.Function;

@Service
public class SkillCalculator {

    private static final Map<Ability, Function<Character, Integer>> ABILITY_SCORE_READERS = Map.of(
            Ability.STR, Character::getStrength,
            Ability.DEX, Character::getDexterity,
            Ability.CON, Character::getConstitution,
            Ability.INT, Character::getIntelligence,
            Ability.WIS, Character::getWisdom,
            Ability.CHA, Character::getCharisma);

    public int calculate(CharacterSkill skill) {
        Character character = skill.getCharacter();
        Integer abilityScore = ABILITY_SCORE_READERS.get(skill.getGoverningAbility()).apply(character);
        int abilityModifier = abilityScore == null ? 0 : CharacterMath.abilityModifier(abilityScore);

        Integer proficiencyBonus = character.getProficiencyBonus();
        int proficiencyScaledBonus = proficiencyBonus == null
                ? 0
                : CharacterMath.proficiencyScaledBonus(skill.getProficiency(), proficiencyBonus);

        int effectiveBase = abilityModifier + proficiencyScaledBonus;
        return ModificationCalculator.resolve(effectiveBase, skill.getModifications());
    }
}
