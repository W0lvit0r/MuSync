package org.wolvitor.CharacterSheet.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ClassSpellBudgetRepository extends JpaRepository<ClassSpellBudget, Long> {
    Optional<ClassSpellBudget> findByClassDefinitionIdAndClassLevel(Long classDefinitionId, int classLevel);

    // Every budget row a whole character might need, in one query
    // (SpellbookAssembler): the single-row lookup above would be one query
    // per class entry. The cross product of definitions and levels comes
    // back -- a Cleric 3 / Bard 2 also gets the cleric's level-2 and the
    // bard's level-3 rows -- so the caller must key by the (definition,
    // level) PAIR and not by definition alone.
    List<ClassSpellBudget> findByClassDefinition_IdInAndClassLevelIn(Collection<Long> classDefinitionIds,
                                                                     Collection<Integer> classLevels);
}
