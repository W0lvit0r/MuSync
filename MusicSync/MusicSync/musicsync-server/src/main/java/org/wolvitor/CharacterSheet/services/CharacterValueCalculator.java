package org.wolvitor.CharacterSheet.services;

import org.springframework.stereotype.Service;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.Modifications.engine.ModificationCalculator;
import org.wolvitor.Modifications.entities.CharacterValueModification;
import org.wolvitor.enums.AdjustableValue;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

// Resolves one of a Character's directly-scalar adjustable values (an
// Ability Score, Armor Class, or Initiative) through the shared
// ModificationCalculator, filtering character.getValueModifications() down
// to the requested slot first.
@Service
public class CharacterValueCalculator {

    private static final Map<AdjustableValue, Function<Character, Integer>> BASE_VALUE_READERS = Map.of(
            AdjustableValue.STRENGTH, Character::getStrength,
            AdjustableValue.DEXTERITY, Character::getDexterity,
            AdjustableValue.CONSTITUTION, Character::getConstitution,
            AdjustableValue.INTELLIGENCE, Character::getIntelligence,
            AdjustableValue.WISDOM, Character::getWisdom,
            AdjustableValue.CHARISMA, Character::getCharisma,
            AdjustableValue.ARMOR_CLASS, Character::getArmorClass,
            AdjustableValue.INITIATIVE, Character::getInitiative);

    public int calculate(Character character, AdjustableValue slot) {
        Integer baseValue = BASE_VALUE_READERS.get(slot).apply(character);
        List<CharacterValueModification> matching = character.getValueModifications().stream()
                .filter(m -> m.getSlot() == slot)
                .toList();
        return ModificationCalculator.resolve(baseValue == null ? 0 : baseValue, matching);
    }
}
