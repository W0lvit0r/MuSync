package org.wolvitor.CharacterSheet.startup;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;
import org.wolvitor.CharacterSheet.repos.ClassSpellBudgetRepository;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.startup.GlobalClassSeeder;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

// Runs against H2 with the real global classes (GlobalClassSeeder), since
// the seeder is now an upsert keyed on the global class's source key.
@DataJpaTest
@Import({GlobalClassSeeder.class, ClassSpellBudgetSeeder.class})
class ClassSpellBudgetSeederTest {

    @Autowired
    private GlobalClassSeeder globalClassSeeder;
    @Autowired
    private ClassSpellBudgetSeeder seeder;
    @Autowired
    private ClassSpellBudgetRepository classSpellBudgetRepository;
    @Autowired
    private CharacterClassRepository characterClassRepository;

    // Both imported seeders already ran once when the test context started
    // (Spring Boot tests publish ApplicationReadyEvent), outside any test
    // transaction. Start every test from empty tables so each one really
    // seeds; the deletes roll back.
    @BeforeEach
    void startEmpty() {
        classSpellBudgetRepository.deleteAll();
        characterClassRepository.deleteAll();
    }

    private List<ClassSpellBudget> seedAll() {
        globalClassSeeder.onStartup();
        seeder.onStartup();
        return classSpellBudgetRepository.findAll();
    }

    @Test
    void seedsTwentyRowsPerCasterGlobalClass() {
        List<ClassSpellBudget> saved = seedAll();

        // Nine caster classes (Bard, Cleric, Druid, Sorcerer, Warlock,
        // Wizard, Paladin, Ranger, Artificer) * 20 levels each. Barbarian,
        // Fighter, Monk and Rogue get no rows at all.
        assertThat(saved).hasSize(180);
        assertThat(saved).allMatch(row -> row.getCharacterClass().isGlobal());

        // Bard level 10 -- PHB Bard table: cantripsKnown steps to 4 at
        // level 10, and spellsKnown jumps from 12 (level 9) to 14 here,
        // then to 15 at level 11.
        ClassSpellBudget bardTen = row(saved, "Bard", 10);
        assertThat(bardTen.getCantripsKnown()).isEqualTo(4);
        assertThat(bardTen.getSpellsKnown()).isEqualTo(14);
        assertThat(row(saved, "Bard", 11).getSpellsKnown()).isEqualTo(15);

        // Wizard level 10: prepared caster -- cantripsKnown from the table,
        // spellsKnown always null (computed by SpellBudgetCalculator).
        ClassSpellBudget wizardTen = row(saved, "Wizard", 10);
        assertThat(wizardTen.getCantripsKnown()).isEqualTo(5);
        assertThat(wizardTen.getSpellsKnown()).isNull();

        // Paladin: genuinely gets no cantrips -- seeded as a real 0, not
        // null/unknown.
        ClassSpellBudget paladinOne = row(saved, "Paladin", 1);
        assertThat(paladinOne.getCantripsKnown()).isEqualTo(0);
        assertThat(paladinOne.getSpellsKnown()).isNull();

        // Ranger level 1: known caster with a genuine 0 spells known before
        // level 2 -- easy to get wrong by one row.
        ClassSpellBudget rangerOne = row(saved, "Ranger", 1);
        assertThat(rangerOne.getCantripsKnown()).isEqualTo(0);
        assertThat(rangerOne.getSpellsKnown()).isEqualTo(0);
        assertThat(row(saved, "Ranger", 2).getSpellsKnown()).isEqualTo(2);
    }

    @Test
    void aSecondRunKeepsTheSameRows() {
        seedAll();

        seeder.onStartup();

        assertThat(classSpellBudgetRepository.findAll()).hasSize(180);
    }

    @Test
    void aHandChangedGlobalRowIsRestored() {
        ClassSpellBudget bardTen = row(seedAll(), "Bard", 10);
        bardTen.setCantripsKnown(99);
        bardTen.setSpellsKnown(null);
        classSpellBudgetRepository.save(bardTen);

        seeder.onStartup();

        ClassSpellBudget restored = classSpellBudgetRepository.findById(bardTen.getId()).orElseThrow();
        assertThat(restored.getCantripsKnown()).isEqualTo(4);
        assertThat(restored.getSpellsKnown()).isEqualTo(14);
        assertThat(classSpellBudgetRepository.findAll()).hasSize(180);
    }

    // Homebrew budgets belong to the DM: the seeder never touches them,
    // even for a homebrew class that replaces a seeded global.
    @Test
    void aHomebrewClassesRowsAreLeftAlone() {
        globalClassSeeder.onStartup();
        CharacterClass homebrew = new CharacterClass(null, 7L, "Cleric (Homebrew)", new ArrayList<>());
        homebrew.setReplacesClass(characterClassRepository.findBySourceKey("cleric").orElseThrow());
        homebrew = characterClassRepository.save(homebrew);
        ClassSpellBudget own = classSpellBudgetRepository.save(new ClassSpellBudget(null, homebrew, 1, 9, null));

        seeder.onStartup();

        assertThat(classSpellBudgetRepository.findByCharacterClass_Id(homebrew.getId()))
                .singleElement()
                .satisfies(row -> {
                    assertThat(row.getId()).isEqualTo(own.getId());
                    assertThat(row.getCantripsKnown()).isEqualTo(9);
                });
    }

    // The spot checks above only sample a handful of the 180 seeded rows.
    // This test compares every level 1..20 cell for every seeded class
    // against literal expected values, typed independently of the
    // seeder's own constants (no reference to ClassSpellBudgetSeeder's
    // arrays), so a single wrong cell anywhere -- not just at the levels
    // the spot checks happen to touch -- fails the build.
    //
    // What this DOES prove: the seeder and this test agree, cell for
    // cell. Since the two are written and edited independently, a future
    // keystroke slip in either file (a mistyped digit, a level shifted by
    // one) fails this test -- see the seeder's git history for a
    // deliberate mutation (one cell corrupted, confirmed this test
    // catches it, then reverted).
    //
    // What this does NOT prove: that either file matches the actual PHB
    // /TCoE tables. Both this test's literals and the seeder's constants
    // were transcribed in the same pass, from the same source, during
    // Task 3's authoring -- a shared transcription error made once and
    // copied into both files would pass here undetected. The verification
    // against the published tables happened once, by hand, during
    // authoring (and again independently by the Task 3 code reviewer,
    // who re-derived the Bard/Ranger/Artificer progressions from the
    // rules and found the numbers correct) -- it is not re-performed by
    // running this test. Treat a green run as "no drift between seeder
    // and test," not as "verified against the rulebook."
    @Test
    void everySeededCellMatchesTheVerifiedPhbAndTcoeTables() {
        List<ClassSpellBudget> saved = seedAll();

        assertThat(cantrips(saved, "Bard")).containsExactly(
                2, 2, 2, 3, 3, 3, 3, 3, 3, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4);
        assertThat(spells(saved, "Bard")).containsExactly(
                4, 5, 6, 7, 8, 9, 10, 11, 12, 14, 15, 15, 16, 18, 19, 19, 20, 22, 22, 22);

        assertThat(cantrips(saved, "Cleric")).containsExactly(
                3, 3, 3, 4, 4, 4, 4, 4, 4, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5);
        assertThat(spells(saved, "Cleric")).containsOnlyNulls();

        assertThat(cantrips(saved, "Druid")).containsExactly(
                2, 2, 2, 3, 3, 3, 3, 3, 3, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4);
        assertThat(spells(saved, "Druid")).containsOnlyNulls();

        assertThat(cantrips(saved, "Wizard")).containsExactly(
                3, 3, 3, 4, 4, 4, 4, 4, 4, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5);
        assertThat(spells(saved, "Wizard")).containsOnlyNulls();

        assertThat(cantrips(saved, "Sorcerer")).containsExactly(
                4, 4, 4, 5, 5, 5, 5, 5, 5, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6);
        assertThat(spells(saved, "Sorcerer")).containsExactly(
                2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 12, 13, 13, 14, 14, 15, 15, 15, 15);

        assertThat(cantrips(saved, "Warlock")).containsExactly(
                2, 2, 2, 3, 3, 3, 3, 3, 3, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4);
        assertThat(spells(saved, "Warlock")).containsExactly(
                2, 3, 4, 5, 6, 7, 8, 9, 10, 10, 11, 11, 12, 12, 13, 13, 14, 14, 15, 15);

        // TCoE Artificer: cantripsKnown steps at level 10 (to 3) and level
        // 14 (to 4) -- an irregular pair of thresholds compared to the
        // full casters' single step at level 10.
        assertThat(cantrips(saved, "Artificer")).containsExactly(
                2, 2, 2, 2, 2, 2, 2, 2, 2, 3, 3, 3, 3, 4, 4, 4, 4, 4, 4, 4);
        assertThat(spells(saved, "Artificer")).containsOnlyNulls();

        // Paladin: genuinely 0 cantrips at every level (a real zero, not
        // unknown), and no spellsKnown row (formula-computed).
        assertThat(cantrips(saved, "Paladin")).containsExactly(
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        assertThat(spells(saved, "Paladin")).containsOnlyNulls();

        // Ranger: also 0 cantrips throughout, but DOES have a spellsKnown
        // row -- starting at a genuine 0 at level 1, the easiest cell in
        // this whole epic to get wrong by one row.
        assertThat(cantrips(saved, "Ranger")).containsExactly(
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        assertThat(spells(saved, "Ranger")).containsExactly(
                0, 2, 3, 3, 4, 4, 5, 5, 6, 6, 7, 7, 8, 8, 9, 9, 10, 10, 11, 11);

        // Barbarian, Fighter, Monk, Rogue get no rows at all.
        assertThat(saved.stream().map(r -> r.getCharacterClass().getName()).distinct())
                .containsExactlyInAnyOrder(
                        "Bard", "Cleric", "Druid", "Wizard", "Sorcerer", "Warlock", "Artificer", "Paladin", "Ranger");
    }

    private static List<Integer> cantrips(List<ClassSpellBudget> saved, String className) {
        return rowsOf(saved, className).stream().map(ClassSpellBudget::getCantripsKnown).collect(Collectors.toList());
    }

    private static List<Integer> spells(List<ClassSpellBudget> saved, String className) {
        return rowsOf(saved, className).stream().map(ClassSpellBudget::getSpellsKnown).collect(Collectors.toList());
    }

    private static List<ClassSpellBudget> rowsOf(List<ClassSpellBudget> saved, String className) {
        return saved.stream()
                .filter(r -> r.getCharacterClass().getName().equals(className))
                .sorted(Comparator.comparingInt(ClassSpellBudget::getClassLevel))
                .toList();
    }

    private static ClassSpellBudget row(List<ClassSpellBudget> saved, String className, int level) {
        return saved.stream()
                .filter(r -> r.getCharacterClass().getName().equals(className) && r.getClassLevel() == level)
                .findFirst()
                .orElseThrow();
    }
}
