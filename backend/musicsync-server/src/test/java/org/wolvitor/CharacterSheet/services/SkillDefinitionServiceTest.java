package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.dtos.CharacterSheet.SkillDefinitionDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CharacterSheetView;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SkillDefinitionServiceTest {

    @Mock
    private SkillDefinitionRepository skillDefinitionRepository;

    private SkillDefinitionService service() {
        return new SkillDefinitionService(skillDefinitionRepository);
    }

    @Test
    void listsEverySkillDefinitionSortedByName() {
        SkillDefinition stealth = new SkillDefinition(2L, "Stealth", Ability.DEX, Set.of(CharacterSheetView.COMBAT));
        SkillDefinition athletics = new SkillDefinition(1L, "Athletics", Ability.STR, Set.of(CharacterSheetView.COMBAT));
        when(skillDefinitionRepository.findAll()).thenReturn(List.of(stealth, athletics));

        ResponseEntity<?> response = service().listSkillDefinitions();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        @SuppressWarnings("unchecked")
        List<SkillDefinitionDTO> body = (List<SkillDefinitionDTO>) response.getBody();
        assertThat(body).extracting(SkillDefinitionDTO::getName).containsExactly("Athletics", "Stealth");
        assertThat(body).extracting(SkillDefinitionDTO::getId).containsExactly(1L, 2L);
        assertThat(body).extracting(SkillDefinitionDTO::getMainAbility).containsExactly(Ability.STR, Ability.DEX);
    }

    @Test
    void returnsAnEmptyListRatherThanNullWhenNoneAreSeeded() {
        when(skillDefinitionRepository.findAll()).thenReturn(List.of());

        ResponseEntity<?> response = service().listSkillDefinitions();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((List<?>) response.getBody()).isEmpty();
    }
}
