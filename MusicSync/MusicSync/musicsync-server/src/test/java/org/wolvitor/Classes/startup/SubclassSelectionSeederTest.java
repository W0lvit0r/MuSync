package org.wolvitor.Classes.startup;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.services.ClassCopier;
import org.wolvitor.enums.FeatureKind;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import({GlobalClassSeeder.class, SubclassSelectionSeeder.class})
class SubclassSelectionSeederTest {

    @Autowired private GlobalClassSeeder globalClassSeeder;
    @Autowired private SubclassSelectionSeeder seeder;
    @Autowired private CharacterClassRepository repository;
    @Autowired private TestEntityManager entityManager;

    // Both seeders already ran at context start (ApplicationReadyEvent),
    // outside the test transaction -- start clean, like GlobalClassSeederTest.
    @BeforeEach
    void startEmpty() {
        repository.deleteAll();
        globalClassSeeder.onStartup();
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void everyGlobalClassGetsExactlyOneSelectionEvenWhenRunTwice() {
        seeder.onStartup();
        // Flush and clear the persistence context between runs so the
        // second onStartup() -- and the assertions below -- read back what
        // is actually persisted, not entities the first-level cache is
        // still holding from run one (a stale in-memory collection would
        // hide a seeder that inserts a duplicate row instead of reusing it).
        entityManager.flush();
        entityManager.clear();
        seeder.onStartup();
        entityManager.flush();
        entityManager.clear();

        for (CharacterClass global : repository.findGlobalClasses()) {
            List<Feature> selections = global.getFeatures().stream()
                    .filter(f -> f.getKind() == FeatureKind.SUBCLASS_SELECTION)
                    .toList();
            assertThat(selections).as(global.getName()).hasSize(1);
        }
        assertSelection("cleric", "Divine Domain", 1);
        assertSelection("sorcerer", "Sorcerous Origin", 1);
        assertSelection("warlock", "Otherworldly Patron", 1);
        assertSelection("druid", "Druid Circle", 2);
        assertSelection("wizard", "Arcane Tradition", 2);
        assertSelection("barbarian", "Primal Path", 3);
        assertSelection("bard", "Bard College", 3);
        assertSelection("fighter", "Martial Archetype", 3);
        assertSelection("monk", "Monastic Tradition", 3);
        assertSelection("paladin", "Sacred Oath", 3);
        assertSelection("ranger", "Ranger Archetype", 3);
        assertSelection("rogue", "Roguish Archetype", 3);
        assertSelection("artificer", "Artificer Specialist", 3);
    }

    @Test
    void correctsAChangedNameOrLevelInPlace() {
        seeder.onStartup();
        entityManager.flush();
        entityManager.clear();

        Feature domain = selectionOf("cleric");
        Long id = domain.getId();
        domain.setName("Domain");
        domain.setLevel(4);
        // Persist the edit and clear the persistence context so the second
        // onStartup() below reloads this feature from the database -- a
        // stale first-level cache would let it "correct" a copy the test
        // never actually wrote, and hide a seeder that no longer fixes an
        // in-place edit.
        entityManager.flush();
        entityManager.clear();

        seeder.onStartup();
        entityManager.flush();
        entityManager.clear();

        Feature again = selectionOf("cleric");
        assertThat(again.getId()).isEqualTo(id);
        assertThat(again.getName()).isEqualTo("Divine Domain");
        assertThat(again.getLevel()).isEqualTo(1);
    }

    // D15: no backfill -- a homebrew class copied before the seeder existed
    // keeps inheriting nothing until its DM adds a selection of its own.
    @Test
    void aHomebrewClassReplacingAGlobalClassGetsNoSelection() {
        CharacterClass globalCleric = repository.findBySourceKey("cleric").orElseThrow();
        CharacterClass homebrew = new ClassCopier().copy(globalCleric, 1L, "Cleric (Homebrew)");
        homebrew.setReplacesClass(globalCleric);
        Long homebrewId = repository.save(homebrew).getId();
        entityManager.flush();
        entityManager.clear();

        seeder.onStartup();
        entityManager.flush();
        entityManager.clear();

        CharacterClass reloaded = repository.findById(homebrewId).orElseThrow();
        assertThat(reloaded.getReplacesClass().getSourceKey()).isEqualTo("cleric");
        assertThat(reloaded.getFeatures())
                .noneMatch(f -> f.getKind() == FeatureKind.SUBCLASS_SELECTION);
        assertThat(selectionOf("cleric").getName()).isEqualTo("Divine Domain");
    }

    private void assertSelection(String sourceKey, String name, int level) {
        Feature selection = selectionOf(sourceKey);
        assertThat(selection.getName()).isEqualTo(name);
        assertThat(selection.getLevel()).isEqualTo(level);
        assertThat(selection.getDescription()).isNotBlank();
    }

    private Feature selectionOf(String sourceKey) {
        return repository.findBySourceKey(sourceKey).orElseThrow().getFeatures().stream()
                .filter(f -> f.getKind() == FeatureKind.SUBCLASS_SELECTION)
                .findFirst().orElseThrow();
    }
}
