package org.wolvitor.CharacterSheet.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.wolvitor.CharacterSheet.repos.ConditionDefinitionRepository;
import org.wolvitor.dtos.CharacterSheet.ConditionDefinitionDTO;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ConditionDefinitionService {

    private final ConditionDefinitionRepository conditionDefinitionRepository;

    public List<ConditionDefinitionDTO> getDefinitions() {
        return conditionDefinitionRepository.findAllByOrderByLabelAsc().stream()
                .map(definition -> new ConditionDefinitionDTO(
                        definition.getCondition(), definition.getLabel(), definition.getDescription()))
                .toList();
    }
}
