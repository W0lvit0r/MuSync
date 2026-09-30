package org.wolvitor.Classes.startup;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.Die;

import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import(GlobalClassSeeder.class)
class GlobalClassSeederTest {

    @Autowired private GlobalClassSeeder seeder;
    @Autowired private CharacterClassRepository repository;

    // The imported seeder already ran once when the test context started
    // (Spring Boot tests publish ApplicationReadyEvent), outside any test
    // transaction. Start every test from an empty table so "created" and
    // "adopted" really are what the test says; the delete rolls back.
    @BeforeEach
    void startEmpty() {
        repository.deleteAll();
    }

    @Test
    void seedsThirteenGlobalClassesOnceEvenWhenRunTwice() {
        seeder.onStartup();
        seeder.onStartup();
        assertThat(repository.findGlobalClasses()).hasSize(13);
        CharacterClass cleric = repository.findBySourceKey("cleric").orElseThrow();
        assertThat(cleric.getHitDie()).isEqualTo(Die.D8);
        assertThat(cleric.getMainAbilities()).hasSize(1);
    }

    @Test
    void everyGlobalClassCarriesItsPhbSavesAndCastingAbility() {
        seeder.onStartup();
        CharacterClass cleric = repository.findBySourceKey("cleric").orElseThrow();
        assertThat(cleric.getSavingThrowProficiencies()).containsExactly(Ability.WIS, Ability.CHA);
        assertThat(cleric.getSpellcastingAbility()).isEqualTo(Ability.WIS);
        CharacterClass fighter = repository.findBySourceKey("fighter").orElseThrow();
        assertThat(fighter.getSavingThrowProficiencies()).containsExactly(Ability.STR, Ability.CON);
        assertThat(fighter.getSpellcastingAbility()).isNull();
        assertThat(repository.findGlobalClasses()).hasSize(13)
                .allSatisfy(c -> assertThat(c.getSavingThrowProficiencies()).hasSize(2));
    }

    @Test
    void updatesAnExistingGlobalByItsSourceKey() {
        seeder.onStartup();
        CharacterClass wizard = repository.findBySourceKey("wizard").orElseThrow();
        wizard.setHitDie(Die.D12);
        wizard.setName("Wizzard");
        repository.save(wizard);

        seeder.onStartup();

        CharacterClass fixed = repository.findBySourceKey("wizard").orElseThrow();
        assertThat(fixed.getHitDie()).isEqualTo(Die.D6);
        assertThat(fixed.getName()).isEqualTo("Wizard");
        assertThat(repository.findGlobalClasses()).hasSize(13);
    }

    @Test
    void adoptsAGlobalWithoutSourceKeyByName() {
        repository.save(new CharacterClass(null, null, "Bard", new ArrayList<>()));
        seeder.onStartup();
        assertThat(repository.findGlobalClasses()).hasSize(13);
        assertThat(repository.findBySourceKey("bard")).isPresent();
    }

    @Test
    void aNewGlobalRenamesACollidingHomebrewClassAndMakesItTheReplacement() {
        CharacterClass homebrew = repository.save(new CharacterClass(null, 5L, " monk", new ArrayList<>()));
        seeder.onStartup();
        CharacterClass renamed = repository.findById(homebrew.getId()).orElseThrow();
        assertThat(renamed.getName()).isEqualTo("monk (Homebrew)");
        assertThat(renamed.getReplacesClass().getSourceKey()).isEqualTo("monk");
    }
}
