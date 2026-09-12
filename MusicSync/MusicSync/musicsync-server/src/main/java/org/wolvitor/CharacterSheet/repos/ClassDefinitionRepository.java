package org.wolvitor.CharacterSheet.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.wolvitor.CharacterSheet.entities.ClassDefinition;

import java.util.Optional;

public interface ClassDefinitionRepository extends JpaRepository<ClassDefinition, Long> {
    Optional<ClassDefinition> findByNameIgnoreCase(String name);
}
