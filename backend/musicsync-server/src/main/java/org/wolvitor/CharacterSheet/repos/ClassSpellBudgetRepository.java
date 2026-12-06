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

    // The class's OWN rows, excluding any subclass-scoped row (D5/Task 9).
    // Every read that builds the CLASS DTO's budget list uses this, not
    // findByCharacterClass_Id: a subclass row belongs to the subclass
    // DTO/endpoint, not the class editor.
    List<ClassSpellBudget> findByCharacterClass_IdAndSubclassIsNull(Long classId);

    // One subclass's own rows (the new PUT .../subclasses/{id}/budgets).
    List<ClassSpellBudget> findBySubclass_Id(Long subclassId);

    // Every subclass-scoped budget row a whole character might need, keyed
    // by subclass rather than by class (SpellbookAssembler, I1). A
    // subclass's rows are looked up by subclass id alone: a homebrew class
    // that replaces a global class and links to that global's subclass must
    // still find the row stored under the GLOBAL parent class, which
    // findByCharacterClass_IdIn(the homebrew's id) can never return.
    List<ClassSpellBudget> findBySubclass_IdInAndClassLevelIn(Collection<Long> subclassIds,
                                                              Collection<Integer> classLevels);

    @Modifying
    @Query("delete from ClassSpellBudget b where b.characterClass.id = :classId")
    void deleteByCharacterClass_Id(@Param("classId") Long classId);

    // The class-budget replace path (ClassManagementService.setBudgets) uses
    // THIS, not deleteByCharacterClass_Id: a class-budget edit must not wipe
    // the subclass rows that live under the same class.
    void deleteByCharacterClass_IdAndSubclassIsNull(Long classId);

    // The subclass-budget replace path (SubclassService.setBudgets).
    void deleteBySubclass_Id(Long subclassId);
}
