package org.wolvitor.CharacterSheet.startup;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.wolvitor.CharacterSheet.entities.ConditionDefinition;
import org.wolvitor.CharacterSheet.repos.ConditionDefinitionRepository;
import org.wolvitor.enums.Conditions;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConditionDefinitionSeederTest {

    @Mock
    private ConditionDefinitionRepository repository;

    @Test
    void seedsEveryConditionIncludingExhaustionWhenTheTableIsEmpty() {
        when(repository.count()).thenReturn(0L);

        new ConditionDefinitionSeeder(repository).onStartup();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ConditionDefinition>> captor = ArgumentCaptor.forClass(List.class);
        verify(repository).saveAll(captor.capture());
        List<ConditionDefinition> seeded = captor.getValue();
        assertThat(seeded).hasSize(Conditions.values().length);
        assertThat(seeded).extracting(ConditionDefinition::getCondition).contains(Conditions.EXHAUSTION);
        assertThat(seeded).allSatisfy(definition -> {
            assertThat(definition.getLabel()).isNotBlank();
            assertThat(definition.getDescription()).isNotBlank();
        });
    }

    @Test
    void isIdempotent() {
        when(repository.count()).thenReturn(15L);

        new ConditionDefinitionSeeder(repository).onStartup();

        verify(repository, never()).saveAll(org.mockito.ArgumentMatchers.anyList());
    }
}
