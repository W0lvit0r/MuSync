package org.wolvitor.CharacterSheet.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.repos.CharacterClassRepository;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// Real-DB proof for ClassManagementService.setBudgets' replace pattern
// (deleteByCharacterClass_Id, flush, then saveAll with rows that reuse the
// SAME (class_id, class_level) keys the deleted rows had). A Mockito-only
// test can't show this: a mock never enforces class_spell_budgets' unique
// constraint on that pair, so it can't tell a correctly-flushed replace
// apart from one that would throw on a real database. Mirrors the style of
// CharacterClassRepositoryTest/CharacterClassEntryRepositoryTest.
@DataJpaTest
class ClassSpellBudgetRepositoryTest {

    @Autowired
    private ClassSpellBudgetRepository classSpellBudgetRepository;

    @Autowired
    private CharacterClassRepository characterClassRepository;

    @Test
    void replacingBudgetRowsWithTheSameLevelsDoesNotViolateTheUniqueConstraint() {
        CharacterClass characterClass = characterClassRepository.save(
                new CharacterClass(null, 1L, "Runeblade", new ArrayList<>()));
        classSpellBudgetRepository.saveAll(List.of(
                new ClassSpellBudget(null, characterClass, 1, 2, null),
                new ClassSpellBudget(null, characterClass, 2, 3, null)));
        classSpellBudgetRepository.flush();

        classSpellBudgetRepository.deleteByCharacterClass_Id(characterClass.getId());
        classSpellBudgetRepository.flush();
        List<ClassSpellBudget> replaced = classSpellBudgetRepository.saveAll(List.of(
                new ClassSpellBudget(null, characterClass, 1, 5, null),
                new ClassSpellBudget(null, characterClass, 2, 6, null)));
        classSpellBudgetRepository.flush();

        assertThat(replaced).hasSize(2);
        assertThat(classSpellBudgetRepository.findByCharacterClass_Id(characterClass.getId()))
                .extracting(ClassSpellBudget::getCantripsKnown)
                .containsExactlyInAnyOrder(5, 6);
    }
}
