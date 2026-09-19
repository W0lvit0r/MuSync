package org.wolvitor.CharacterSheet.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.wolvitor.CharacterSheet.entities.ConditionDefinition;

import java.util.List;

public interface ConditionDefinitionRepository extends JpaRepository<ConditionDefinition, Long> {

    List<ConditionDefinition> findAllByOrderByLabelAsc();
}
