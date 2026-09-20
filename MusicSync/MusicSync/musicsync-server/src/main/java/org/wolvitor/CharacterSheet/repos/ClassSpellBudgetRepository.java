package org.wolvitor.CharacterSheet.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;

import java.util.Optional;

public interface ClassSpellBudgetRepository extends JpaRepository<ClassSpellBudget, Long> {
    Optional<ClassSpellBudget> findByClassDefinitionIdAndClassLevel(Long classDefinitionId, int classLevel);
}
