package org.wolvitor.CharacterSheet.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;

import java.util.List;
import java.util.Optional;

public interface SkillDefinitionRepository extends JpaRepository<SkillDefinition, Long> {
    Optional<SkillDefinition> findByNameIgnoreCase(String name);

    // Part A P3: the standard skills are those with at least one sheet view.
    // The inner join drops definitions without views and loads the views in
    // the same statement (SkillDefinition.views is lazy).
    @Query("select distinct d from SkillDefinition d join fetch d.views")
    List<SkillDefinition> findStandard();
}
