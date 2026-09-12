package org.wolvitor.CharacterSheet.startup;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.enums.CharacterSheetView;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SkillDefinitionSeederTest {

    @Mock
    private SkillDefinitionRepository skillDefinitionRepository;

    @Test
    @SuppressWarnings("unchecked")
    void seedsAllEighteenSkillsWithTheirViewsWhenTableIsEmpty() {
        when(skillDefinitionRepository.count()).thenReturn(0L);

        new SkillDefinitionSeeder(skillDefinitionRepository).onStartup();

        ArgumentCaptor<List<SkillDefinition>> captor = ArgumentCaptor.forClass(List.class);
        verify(skillDefinitionRepository).saveAll(captor.capture());
        List<SkillDefinition> saved = captor.getValue();
        assertThat(saved).hasSize(18);

        SkillDefinition animalHandling = saved.stream().filter(s -> s.getName().equals("Animal Handling")).findFirst().orElseThrow();
        assertThat(animalHandling.getViews()).containsExactlyInAnyOrder(CharacterSheetView.COMBAT, CharacterSheetView.EXPLORATION);

        SkillDefinition medicine = saved.stream().filter(s -> s.getName().equals("Medicine")).findFirst().orElseThrow();
        assertThat(medicine.getViews()).containsExactlyInAnyOrder(
                CharacterSheetView.COMBAT, CharacterSheetView.EXPLORATION, CharacterSheetView.SOCIAL);

        SkillDefinition history = saved.stream().filter(s -> s.getName().equals("History")).findFirst().orElseThrow();
        assertThat(history.getViews()).containsExactly(CharacterSheetView.EXPLORATION);
    }

    @Test
    void doesNothingWhenTableAlreadyHasRows() {
        when(skillDefinitionRepository.count()).thenReturn(18L);

        new SkillDefinitionSeeder(skillDefinitionRepository).onStartup();

        verify(skillDefinitionRepository, never()).saveAll(any());
    }
}
