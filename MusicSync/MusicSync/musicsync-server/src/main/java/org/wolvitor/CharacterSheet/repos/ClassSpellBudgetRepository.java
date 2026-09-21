package org.wolvitor.CharacterSheet.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;

import java.util.Collection;
import java.util.List;

public interface ClassSpellBudgetRepository extends JpaRepository<ClassSpellBudget, Long> {

    // Every budget row a whole character might need, in one query
    // (SpellbookAssembler) rather than one query per class entry. The cross
    // product of classes and levels comes back -- a Cleric 3 / Bard 2 also
    // gets the cleric's level-2 and the bard's level-3 rows -- so the caller
    // must key by the (class, level) PAIR and not by class alone.
    List<ClassSpellBudget> findByCharacterClass_IdInAndClassLevelIn(Collection<Long> classIds,
                                                                   Collection<Integer> classLevels);

    List<ClassSpellBudget> findByCharacterClass_IdIn(Collection<Long> classIds);

    List<ClassSpellBudget> findByCharacterClass_Id(Long classId);

    @Modifying
    @Query("delete from ClassSpellBudget b where b.characterClass.id = :classId")
    void deleteByCharacterClass_Id(@Param("classId") Long classId);
}
