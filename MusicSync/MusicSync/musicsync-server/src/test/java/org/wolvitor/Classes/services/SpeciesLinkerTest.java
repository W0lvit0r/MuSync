package org.wolvitor.Classes.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.SizeEnum;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class SpeciesLinkerTest {

    private final SpeciesLinker linker = new SpeciesLinker();

    private static Species species(Set<SizeEnum> sizes, Set<Ability> abilities) {
        Species species = new Species(1L, 7L, null, "Eladrin (Nox)");
        species.getSizes().addAll(sizes);
        species.getSpellcastingAbilities().addAll(abilities);
        return species;
    }

    private static Character character(Integer intelligence, Integer wisdom, Integer charisma, SizeEnum size) {
        Character character = new Character();
        character.setIntelligence(intelligence);
        character.setWisdom(wisdom);
        character.setCharisma(charisma);
        character.setSize(size);
        return character;
    }

    @Test
    void choosesTheHighestAllowedAbility() { // D11 [mutate]
        Character character = character(12, 16, 14, SizeEnum.MEDIUM);

        linker.link(character, species(Set.of(SizeEnum.MEDIUM), Set.of(Ability.INT, Ability.WIS, Ability.CHA)));

        assertThat(character.getLinkedSpecies()).isNotNull();
        assertThat(character.getSpeciesSpellcastingAbility()).isEqualTo(Ability.WIS);
        assertThat(character.isManualReview()).isFalse();
    }

    @Test
    void aTieLeavesItEmptyAndFlags() { // D11 [mutate]
        Character character = character(16, 16, 10, SizeEnum.MEDIUM);

        linker.link(character, species(Set.of(), Set.of(Ability.CHA, Ability.WIS, Ability.INT)));

        assertThat(character.getSpeciesSpellcastingAbility()).isNull();
        assertThat(character.getManualReviewReason())
                .isEqualTo("Species spellcasting ability tie between INT, WIS for species 'Eladrin (Nox)'");
    }

    @Test
    void anEmptySetGivesNoAbilityAndNoFlag() {
        Character character = character(10, 10, 10, SizeEnum.MEDIUM);

        linker.link(character, species(Set.of(), Set.of()));

        assertThat(character.getSpeciesSpellcastingAbility()).isNull();
        assertThat(character.isManualReview()).isFalse();
    }

    @Test
    void aSingleAllowedAbilityIsChosenWithoutScores() { // A2
        Character character = character(null, null, null, null);

        linker.link(character, species(Set.of(), Set.of(Ability.CHA)));

        assertThat(character.getSpeciesSpellcastingAbility()).isEqualTo(Ability.CHA);
    }

    @Test
    void noScoresAtAllFlags() { // A2
        Character character = character(null, null, null, null);

        linker.link(character, species(Set.of(), Set.of(Ability.INT, Ability.WIS)));

        assertThat(character.getSpeciesSpellcastingAbility()).isNull();
        assertThat(character.getManualReviewReason())
                .isEqualTo("Species spellcasting ability can't be chosen for species 'Eladrin (Nox)': no ability scores");
    }

    @Test
    void aSizeOutsideTheAllowedSetFlagsButIsKept() { // D10 [mutate]
        Character character = character(10, 10, 10, SizeEnum.LARGE);

        linker.link(character, species(Set.of(SizeEnum.SMALL, SizeEnum.MEDIUM), Set.of()));

        assertThat(character.getSize()).isEqualTo(SizeEnum.LARGE);
        assertThat(character.getManualReviewReason()).isEqualTo("Size 'LARGE' is not allowed for species 'Eladrin (Nox)'");
    }

    @Test
    void aNullSizeOrAnEmptySetIsNotFlagged() { // D10, A7
        Character noSize = character(10, 10, 10, null);
        Character noRule = character(10, 10, 10, SizeEnum.HUGE);

        linker.link(noSize, species(Set.of(SizeEnum.SMALL), Set.of()));
        linker.link(noRule, species(Set.of(), Set.of()));

        assertThat(noSize.isManualReview()).isFalse();
        assertThat(noRule.isManualReview()).isFalse();
    }

    @Test
    void clearingTheLinkClearsTheAbility() {
        Character character = character(10, 16, 10, SizeEnum.MEDIUM);
        linker.link(character, species(Set.of(), Set.of(Ability.WIS)));

        linker.link(character, null);

        assertThat(character.getLinkedSpecies()).isNull();
        assertThat(character.getSpeciesSpellcastingAbility()).isNull();
    }
}
