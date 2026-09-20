package org.wolvitor.CharacterSheet.startup;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.wolvitor.CharacterSheet.entities.ClassDefinition;
import org.wolvitor.CharacterSheet.repos.ClassDefinitionRepository;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.enums.Die;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ClassDefinitionSeederTest {

    @Mock
    private ClassDefinitionRepository classDefinitionRepository;

    @Test
    @SuppressWarnings("unchecked")
    void seedsAllThirteenClassesWhenTableIsEmpty() {
        when(classDefinitionRepository.count()).thenReturn(0L);

        new ClassDefinitionSeeder(classDefinitionRepository).onStartup();

        ArgumentCaptor<List<ClassDefinition>> captor = ArgumentCaptor.forClass(List.class);
        verify(classDefinitionRepository).saveAll(captor.capture());
        List<ClassDefinition> saved = captor.getValue();
        assertThat(saved).hasSize(13);
        assertThat(saved).extracting(ClassDefinition::getName)
                .containsExactlyInAnyOrder("Artificer", "Barbarian", "Bard", "Cleric", "Druid",
                        "Fighter", "Monk", "Paladin", "Ranger", "Rogue", "Sorcerer", "Warlock", "Wizard");

        ClassDefinition barbarian = saved.stream().filter(c -> c.getName().equals("Barbarian")).findFirst().orElseThrow();
        assertThat(barbarian.getMainAbilities()).containsExactly(Ability.STR);
        assertThat(barbarian.getHitDie()).isEqualTo(Die.D12);

        ClassDefinition fighter = saved.stream().filter(c -> c.getName().equals("Fighter")).findFirst().orElseThrow();
        assertThat(fighter.getMainAbilities()).containsExactly(Ability.STR, Ability.DEX);
        assertThat(fighter.getHitDie()).isEqualTo(Die.D10);

        // Sample the caster progressions: a non-caster, a full caster, a
        // half caster that rounds down, and the two progressions that only
        // exist to distinguish one class each (Artificer rounds up, Warlock
        // is a separate pool).
        assertThat(barbarian.getCasterProgression()).isEqualTo(CasterProgression.NONE);
        assertThat(fighter.getCasterProgression()).isEqualTo(CasterProgression.NONE);
        ClassDefinition wizard = saved.stream().filter(c -> c.getName().equals("Wizard")).findFirst().orElseThrow();
        assertThat(wizard.getCasterProgression()).isEqualTo(CasterProgression.FULL);
        ClassDefinition paladin = saved.stream().filter(c -> c.getName().equals("Paladin")).findFirst().orElseThrow();
        assertThat(paladin.getCasterProgression()).isEqualTo(CasterProgression.HALF);
        ClassDefinition artificer = saved.stream().filter(c -> c.getName().equals("Artificer")).findFirst().orElseThrow();
        assertThat(artificer.getCasterProgression()).isEqualTo(CasterProgression.HALF_UP);
        ClassDefinition warlock = saved.stream().filter(c -> c.getName().equals("Warlock")).findFirst().orElseThrow();
        assertThat(warlock.getCasterProgression()).isEqualTo(CasterProgression.PACT);
    }

    @Test
    void doesNothingWhenTableAlreadyHasRows() {
        when(classDefinitionRepository.count()).thenReturn(13L);

        new ClassDefinitionSeeder(classDefinitionRepository).onStartup();

        verify(classDefinitionRepository, never()).saveAll(any());
    }
}
