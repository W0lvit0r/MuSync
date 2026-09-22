package org.wolvitor.Classes.services;

import org.springframework.stereotype.Component;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.pdfimport.ManualReviewNotes;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.enums.Ability;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

// What setting a character's species does (species D9-D11), shared by the
// DM assignment route and the PDF import. The caller has already checked
// that the species is a leaf the character's campaign can see.
@Component
public class SpeciesLinker {

    private static final Map<Ability, Function<Character, Integer>> SCORES = Map.of(
            Ability.STR, Character::getStrength,
            Ability.DEX, Character::getDexterity,
            Ability.CON, Character::getConstitution,
            Ability.INT, Character::getIntelligence,
            Ability.WIS, Character::getWisdom,
            Ability.CHA, Character::getCharisma);

    // null clears the link and the chosen ability.
    public void link(Character character, Species species) {
        character.setLinkedSpecies(species);
        if (species == null) {
            character.setSpeciesSpellcastingAbility(null);
            return;
        }
        checkSize(character, species);
        character.setSpeciesSpellcastingAbility(chooseAbility(character, species));
    }

    // D10 / A7: flag, never change the character's size.
    private static void checkSize(Character character, Species species) {
        if (character.getSize() == null || species.getSizes().isEmpty()
                || species.getSizes().contains(character.getSize())) {
            return;
        }
        ManualReviewNotes.flag(character,
                "Size '" + character.getSize() + "' is not allowed for species '" + species.getName() + "'");
    }

    // D11 / A2: the allowed ability with the highest stored score. Enum
    // order keeps the tie message stable.
    static Ability chooseAbility(Character character, Species species) {
        List<Ability> candidates = Arrays.stream(Ability.values())
                .filter(species.getSpellcastingAbilities()::contains)
                .toList();
        if (candidates.isEmpty()) {
            return null;
        }
        if (candidates.size() == 1) {
            return candidates.get(0);
        }
        Integer best = candidates.stream()
                .map(ability -> SCORES.get(ability).apply(character))
                .filter(Objects::nonNull)
                .max(Integer::compare)
                .orElse(null);
        if (best == null) {
            ManualReviewNotes.flag(character, "Species spellcasting ability can't be chosen for species '"
                    + species.getName() + "': no ability scores");
            return null;
        }
        List<Ability> top = candidates.stream()
                .filter(ability -> best.equals(SCORES.get(ability).apply(character)))
                .toList();
        if (top.size() > 1) {
            ManualReviewNotes.flag(character, "Species spellcasting ability tie between "
                    + top.stream().map(Enum::name).collect(Collectors.joining(", "))
                    + " for species '" + species.getName() + "'");
            return null;
        }
        return top.get(0);
    }
}
