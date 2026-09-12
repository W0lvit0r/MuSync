package org.wolvitor.CharacterSheet.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;

import java.util.Optional;

public interface SkillDefinitionRepository extends JpaRepository<SkillDefinition, Long> {
    Optional<SkillDefinition> findByNameIgnoreCase(String name);
}
