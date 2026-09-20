package org.wolvitor.CharacterSheet.startup;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.wolvitor.CharacterSheet.entities.ClassDefinition;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;
import org.wolvitor.CharacterSheet.repos.ClassDefinitionRepository;
import org.wolvitor.CharacterSheet.repos.ClassSpellBudgetRepository;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ClassSpellBudgetSeederTest {

    @Mock
    private ClassSpellBudgetRepository classSpellBudgetRepository;

    @Mock
    private ClassDefinitionRepository classDefinitionRepository;

    @Test
    @SuppressWarnings("unchecked")
    void seedsTwentyRowsPerCasterClassWhenTableIsEmpty() {
        when(classSpellBudgetRepository.count()).thenReturn(0L);
        when(classDefinitionRepository.findByNameIgnoreCase(anyString()))
                .thenAnswer(invocation -> {
                    String name = invocation.getArgument(0);
                    ClassDefinition definition = new ClassDefinition();
                    definition.setName(name);
                    return Optional.of(definition);
                });

        new ClassSpellBudgetSeeder(classSpellBudgetRepository, classDefinitionRepository).onStartup();

        ArgumentCaptor<List<ClassSpellBudget>> captor = ArgumentCaptor.forClass(List.class);
        verify(classSpellBudgetRepository).saveAll(captor.capture());
        List<ClassSpellBudget> saved = captor.getValue();

        // Nine caster classes (Bard, Cleric, Druid, Sorcerer, Warlock,
        // Wizard, Paladin, Ranger, Artificer) * 20 levels each. Barbarian,
        // Fighter, Monk and Rogue get no rows at all.
        assertThat(saved).hasSize(180);

        // Bard level 10 -- PHB Bard table: cantripsKnown steps to 4 at
        // level 10, and spellsKnown jumps from 12 (level 9) to 14 here,
        // then to 15 at level 11. (The task brief's own step-5 prose says
        // 15 for level 10 -- that's level 11's value; the seeded array
        // itself, and this assertion, use the verified PHB value of 14.)
        ClassSpellBudget bardTen = row(saved, "Bard", 10);
        assertThat(bardTen.getCantripsKnown()).isEqualTo(4);
        assertThat(bardTen.getSpellsKnown()).isEqualTo(14);

        ClassSpellBudget bardEleven = row(saved, "Bard", 11);
        assertThat(bardEleven.getSpellsKnown()).isEqualTo(15);

        // Wizard level 10: prepared caster -- cantripsKnown from the table,
        // spellsKnown always null (computed by SpellBudgetCalculator).
        ClassSpellBudget wizardTen = row(saved, "Wizard", 10);
        assertThat(wizardTen.getCantripsKnown()).isEqualTo(5);
        assertThat(wizardTen.getSpellsKnown()).isNull();

        // Paladin: genuinely gets no cantrips -- seeded as a real 0, not
        // null/unknown.
        ClassSpellBudget paladinOne = row(saved, "Paladin", 1);
        assertThat(paladinOne.getCantripsKnown()).isEqualTo(0);
        assertThat(paladinOne.getSpellsKnown()).isNull();

        // Ranger level 1: known caster with a genuine 0 spells known before
        // level 2 -- easy to get wrong by one row.
        ClassSpellBudget rangerOne = row(saved, "Ranger", 1);
        assertThat(rangerOne.getCantripsKnown()).isEqualTo(0);
        assertThat(rangerOne.getSpellsKnown()).isEqualTo(0);
        ClassSpellBudget rangerTwo = row(saved, "Ranger", 2);
        assertThat(rangerTwo.getSpellsKnown()).isEqualTo(2);
    }

    @Test
    void doesNothingWhenTableAlreadyHasRows() {
        when(classSpellBudgetRepository.count()).thenReturn(180L);

        new ClassSpellBudgetSeeder(classSpellBudgetRepository, classDefinitionRepository).onStartup();

        verify(classSpellBudgetRepository, never()).saveAll(any());
        verifyNoInteractions(classDefinitionRepository);
    }

    private static ClassSpellBudget row(List<ClassSpellBudget> saved, String className, int level) {
        return saved.stream()
                .filter(r -> r.getClassDefinition().getName().equals(className) && r.getClassLevel() == level)
                .findFirst()
                .orElseThrow();
    }
}
