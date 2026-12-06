package org.wolvitor.CharacterSheet.startup;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;
import org.wolvitor.CharacterSheet.repos.ClassSpellBudgetRepository;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.migrations.PostgresMigrationTestBase;

import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

// Regression for the review finding C1: a subclass-scoped budget row (added
// through the new PUT .../subclasses/{id}/budgets, reachable on a GLOBAL
// class the same as any other) used to make onStartup() throw. The old
// findByCharacterClass_Id lookup returned both the class's own rows and any
// subclass-scoped rows for the same class, and Collectors.toMap threw
// "Duplicate key" the moment an own row and a subclass row shared a
// classLevel -- exactly the shape a global caster class with a seeded own
// row plus a DM-entered subclass row produces.
//
// Testcontainers/real Postgres, like SubclassBudgetTest beside which this
// sits conceptually: the bug is about a second seeder run finding rows that
// a previous run (or a DM's PUT) already created, not about H2 vs Postgres
// per se, but this keeps it in the same real-schema harness as the rest of
// the subclass-budget regression coverage.
@Import(ClassSpellBudgetSeeder.class)
class ClassSpellBudgetSeederSubclassGuardTest extends PostgresMigrationTestBase {

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private ClassSpellBudgetSeeder seeder;
    @Autowired
    private ClassSpellBudgetRepository classSpellBudgetRepository;
    @Autowired
    private CharacterClassRepository characterClassRepository;

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void seederIgnoresSubclassScopedRowsAndDoesNotThrow() {
        CharacterClass wizard = new CharacterClass(null, null, "Wizard", new ArrayList<>());
        wizard.setSourceKey("wizard");
        wizard = entityManager.persist(wizard);
        Subclass evocation = entityManager.persist(new Subclass(null, wizard, null, "School of Evocation"));
        flushAndClear();

        // First boot: seeds the class's own 20 rows (subclass IS NULL).
        seeder.onStartup();
        flushAndClear();

        // A DM later enters a subclass-scoped row at a level the seeder also
        // writes -- level 5, well within the seeder's 1..20 range.
        Long wizardId = wizard.getId();
        CharacterClass managedWizard = characterClassRepository.findById(wizardId).orElseThrow();
        ClassSpellBudget subclassRow = new ClassSpellBudget(null, managedWizard, 5, 1, null);
        subclassRow.setSubclass(evocation);
        entityManager.persist(subclassRow);
        flushAndClear();

        // A second boot must not throw the Collectors.toMap "Duplicate key"
        // that the class's own level-5 row and the subclass's level-5 row
        // used to cause.
        assertThatCode(() -> seeder.onStartup()).doesNotThrowAnyException();
        flushAndClear();

        // The subclass row must be untouched -- the seeder only ever writes
        // the class's own (subclass IS NULL) rows.
        assertThat(classSpellBudgetRepository.findBySubclass_Id(evocation.getId()))
                .singleElement()
                .satisfies(row -> {
                    assertThat(row.getCantripsKnown()).isEqualTo(1);
                    assertThat(row.getSpellsKnown()).isNull();
                });

        // The class's own rows are exactly the 20 seeded levels, still.
        assertThat(classSpellBudgetRepository.findByCharacterClass_IdAndSubclassIsNull(wizardId)).hasSize(20);
    }
}
