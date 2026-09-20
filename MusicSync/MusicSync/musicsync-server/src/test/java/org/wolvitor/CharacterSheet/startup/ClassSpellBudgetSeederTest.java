package org.wolvitor.CharacterSheet.startup;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.wolvitor.CharacterSheet.entities.ClassDefinition;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;
import org.wolvitor.CharacterSheet.repos.ClassDefinitionRepository;
import org.wolvitor.CharacterSheet.repos.ClassSpellBudgetRepository;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ClassSpellBudgetSeederTest {

    @Mock
    private ClassSpellBudgetRepository classSpellBudgetRepository;

    @Mock
    private ClassDefinitionRepository classDefinitionRepository;

    @Test
    @SuppressWarnings("unchecked")
    void seedsTwentyRowsPerCasterClassWhenTableIsEmpty() {
        when(classSpellBudgetRepository.count()).thenReturn(0L);
        when(classDefinitionRepository.findByNameIgnoreCase(anyString()))
                .thenAnswer(invocation -> {
                    String name = invocation.getArgument(0);
                    ClassDefinition definition = new ClassDefinition();
                    definition.setName(name);
                    return Optional.of(definition);
                });

        new ClassSpellBudgetSeeder(classSpellBudgetRepository, classDefinitionRepository).onStartup();

        ArgumentCaptor<List<ClassSpellBudget>> captor = ArgumentCaptor.forClass(List.class);
        verify(classSpellBudgetRepository).saveAll(captor.capture());
        List<ClassSpellBudget> saved = captor.getValue();

        // Nine caster classes (Bard, Cleric, Druid, Sorcerer, Warlock,
        // Wizard, Paladin, Ranger, Artificer) * 20 levels each. Barbarian,
        // Fighter, Monk and Rogue get no rows at all.
        assertThat(saved).hasSize(180);

        // Bard level 10 -- PHB Bard table: cantripsKnown steps to 4 at
        // level 10, and spellsKnown jumps from 12 (level 9) to 14 here,
        // then to 15 at level 11. (The task brief's own step-5 prose says
        // 15 for level 10 -- that's level 11's value; the seeded array
        // itself, and this assertion, use the verified PHB value of 14.)
        ClassSpellBudget bardTen = row(saved, "Bard", 10);
        assertThat(bardTen.getCantripsKnown()).isEqualTo(4);
        assertThat(bardTen.getSpellsKnown()).isEqualTo(14);

        ClassSpellBudget bardEleven = row(saved, "Bard", 11);
        assertThat(bardEleven.getSpellsKnown()).isEqualTo(15);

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
        ClassSpellBudget rangerTwo = row(saved, "Ranger", 2);
        assertThat(rangerTwo.getSpellsKnown()).isEqualTo(2);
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
    @SuppressWarnings("unchecked")
    void everySeededCellMatchesTheVerifiedPhbAndTcoeTables() {
        when(classSpellBudgetRepository.count()).thenReturn(0L);
        when(classDefinitionRepository.findByNameIgnoreCase(anyString()))
                .thenAnswer(invocation -> {
                    String name = invocation.getArgument(0);
                    ClassDefinition definition = new ClassDefinition();
                    definition.setName(name);
                    return Optional.of(definition);
                });

        new ClassSpellBudgetSeeder(classSpellBudgetRepository, classDefinitionRepository).onStartup();

        ArgumentCaptor<List<ClassSpellBudget>> captor = ArgumentCaptor.forClass(List.class);
        verify(classSpellBudgetRepository).saveAll(captor.capture());
        List<ClassSpellBudget> saved = captor.getValue();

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
        assertThat(saved.stream().map(r -> r.getClassDefinition().getName()).distinct())
                .containsExactlyInAnyOrder(
                        "Bard", "Cleric", "Druid", "Wizard", "Sorcerer", "Warlock", "Artificer", "Paladin", "Ranger");
    }

    private static List<Integer> cantrips(List<ClassSpellBudget> saved, String className) {
        return saved.stream()
                .filter(r -> r.getClassDefinition().getName().equals(className))
                .sorted(Comparator.comparingInt(ClassSpellBudget::getClassLevel))
                .map(ClassSpellBudget::getCantripsKnown)
                .collect(Collectors.toList());
    }

    private static List<Integer> spells(List<ClassSpellBudget> saved, String className) {
        return saved.stream()
                .filter(r -> r.getClassDefinition().getName().equals(className))
                .sorted(Comparator.comparingInt(ClassSpellBudget::getClassLevel))
                .map(ClassSpellBudget::getSpellsKnown)
                .collect(Collectors.toList());
    }

    @Test
    void doesNothingWhenTableAlreadyHasRows() {
        when(classSpellBudgetRepository.count()).thenReturn(180L);

        new ClassSpellBudgetSeeder(classSpellBudgetRepository, classDefinitionRepository).onStartup();

        verify(classSpellBudgetRepository, never()).saveAll(any());
        verifyNoInteractions(classDefinitionRepository);
    }

    private static ClassSpellBudget row(List<ClassSpellBudget> saved, String className, int level) {
        return saved.stream()
                .filter(r -> r.getClassDefinition().getName().equals(className) && r.getClassLevel() == level)
                .findFirst()
                .orElseThrow();
    }
}
