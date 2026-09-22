package org.wolvitor.Classes.startup;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.enums.FeatureKind;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import({GlobalClassSeeder.class, SubclassSelectionSeeder.class})
class SubclassSelectionSeederTest {

    @Autowired private GlobalClassSeeder globalClassSeeder;
    @Autowired private SubclassSelectionSeeder seeder;
    @Autowired private CharacterClassRepository repository;

    // Both seeders already ran at context start (ApplicationReadyEvent),
    // outside the test transaction -- start clean, like GlobalClassSeederTest.
    @BeforeEach
    void startEmpty() {
        repository.deleteAll();
        globalClassSeeder.onStartup();
    }

    @Test
    void everyGlobalClassGetsExactlyOneSelectionEvenWhenRunTwice() {
        seeder.onStartup();
        seeder.onStartup();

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
        Feature domain = selectionOf("cleric");
        Long id = domain.getId();
        domain.setName("Domain");
        domain.setLevel(4);

        seeder.onStartup();

        Feature again = selectionOf("cleric");
        assertThat(again.getId()).isEqualTo(id);
        assertThat(again.getName()).isEqualTo("Divine Domain");
        assertThat(again.getLevel()).isEqualTo(1);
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
