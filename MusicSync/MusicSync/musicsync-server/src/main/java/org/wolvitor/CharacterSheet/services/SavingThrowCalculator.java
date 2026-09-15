package org.wolvitor.CharacterSheet.services;

import org.springframework.stereotype.Service;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.Modifications.engine.ModificationCalculator;
import org.wolvitor.Modifications.entities.SavingThrowModification;
import org.wolvitor.enums.Ability;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

@Service
public class SavingThrowCalculator {

    private static final Map<Ability, Function<Character, Integer>> BASE_VALUE_READERS = Map.of(
            Ability.STR, Character::getSavingThrowStrength,
            Ability.DEX, Character::getSavingThrowDexterity,
            Ability.CON, Character::getSavingThrowConstitution,
            Ability.INT, Character::getSavingThrowIntelligence,
            Ability.WIS, Character::getSavingThrowWisdom,
            Ability.CHA, Character::getSavingThrowCharisma);

    private static final Map<Ability, Predicate<Character>> PROFICIENCY_READERS = Map.of(
            Ability.STR, Character::isSavingThrowStrengthProficient,
            Ability.DEX, Character::isSavingThrowDexterityProficient,
            Ability.CON, Character::isSavingThrowConstitutionProficient,
            Ability.INT, Character::isSavingThrowIntelligenceProficient,
            Ability.WIS, Character::isSavingThrowWisdomProficient,
            Ability.CHA, Character::isSavingThrowCharismaProficient);

    public int calculate(Character character, Ability ability) {
        Integer rawModifier = BASE_VALUE_READERS.get(ability).apply(character);
        boolean proficient = PROFICIENCY_READERS.get(ability).test(character);
        Integer proficiencyBonus = character.getProficiencyBonus();

        int effectiveBase = (rawModifier == null ? 0 : rawModifier)
                + (proficient && proficiencyBonus != null ? proficiencyBonus : 0);

        List<SavingThrowModification> matching = character.getSavingThrowModifications().stream()
                .filter(m -> m.getAbility() == ability)
                .toList();
        return ModificationCalculator.resolve(effectiveBase, matching);
    }
}
