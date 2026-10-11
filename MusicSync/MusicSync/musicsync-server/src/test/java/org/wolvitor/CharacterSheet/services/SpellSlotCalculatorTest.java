package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.dtos.CharacterSheet.SpellSlotsDTO;
import org.wolvitor.enums.CasterProgression;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SpellSlotCalculatorTest {

    private final SpellSlotCalculator calculator = new SpellSlotCalculator(new CasterProgressionResolver());

    private static Class classEntry(CasterProgression progression, int level) {
        CharacterClass linked = new CharacterClass();
        linked.setCasterProgression(progression);
        Class entry = new Class();
        entry.setLinkedClass(linked);
        entry.setLevel(level);
        return entry;
    }

    // Same fixture, plus a linked subclass carrying its own progression --
    // for exercising CasterProgressionResolver's subclass-overrides-class
    // precedence through the real calculate() path, not just the resolver
    // in isolation.
    private static Class classEntryWithSubclass(CasterProgression classProgression,
                                                 CasterProgression subclassProgression, int level) {
        Class entry = classEntry(classProgression, level);
        Subclass subclass = new Subclass(null, entry.getLinkedClass(), null, "Eldritch Knight");
        subclass.setCasterProgression(subclassProgression);
        entry.setLinkedSubclass(subclass);
        return entry;
    }

    @Test
    void aFullCasterUsesItsLevelDirectly() {
        SpellSlotsDTO slots = calculator.calculate(List.of(classEntry(CasterProgression.FULL, 5)));

        assertThat(slots.getSlotsByLevel()).containsExactly(4, 3, 2, 0, 0, 0, 0, 0, 0);
    }

    @Test
    void aTwentiethLevelFullCasterGetsTheTopRow() {
        SpellSlotsDTO slots = calculator.calculate(List.of(classEntry(CasterProgression.FULL, 20)));

        assertThat(slots.getSlotsByLevel()).containsExactly(4, 3, 3, 3, 3, 2, 2, 1, 1);
    }

    // A single-class Paladin 1 has NO slots. ceil(1/2) would wrongly give
    // them a caster level of 1, so the rule needs the level-1 exception.
    @Test
    void aSingleClassPaladinAtLevelOneHasNoSlots() {
        SpellSlotsDTO slots = calculator.calculate(List.of(classEntry(CasterProgression.HALF, 1)));

        assertThat(slots.getSlotsByLevel()).containsOnly(0);
    }

    @Test
    void aSingleClassPaladinAtLevelTwoGetsTwoFirstLevelSlots() {
        SpellSlotsDTO slots = calculator.calculate(List.of(classEntry(CasterProgression.HALF, 2)));

        assertThat(slots.getSlotsByLevel()).containsExactly(2, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    // The PHB Paladin table at level 5 is 4x1st and 2x2nd -- i.e. caster
    // level 3, which is ceil(5/2), NOT floor(5/2) = 2. Single-class
    // half-casters effectively round up.
    @Test
    void aSingleClassPaladinAtLevelFiveMatchesThePhbTable() {
        SpellSlotsDTO slots = calculator.calculate(List.of(classEntry(CasterProgression.HALF, 5)));

        assertThat(slots.getSlotsByLevel()).containsExactly(4, 2, 0, 0, 0, 0, 0, 0, 0);
    }

    @Test
    void aSingleClassPaladinAtLevelNineMatchesThePhbTable() {
        SpellSlotsDTO slots = calculator.calculate(List.of(classEntry(CasterProgression.HALF, 9)));

        assertThat(slots.getSlotsByLevel()).containsExactly(4, 3, 2, 0, 0, 0, 0, 0, 0);
    }

    // Artificer rounds up with no level-1 exception: an Artificer 1 does
    // get 2 first-level slots. This is why HALF_UP is its own member.
    @Test
    void aSingleClassArtificerAtLevelOneGetsSlots() {
        SpellSlotsDTO slots = calculator.calculate(List.of(classEntry(CasterProgression.HALF_UP, 1)));

        assertThat(slots.getSlotsByLevel()).containsExactly(2, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    @Test
    void aNonCasterHasNoSlots() {
        SpellSlotsDTO slots = calculator.calculate(List.of(classEntry(CasterProgression.NONE, 20)));

        assertThat(slots.getSlotsByLevel()).containsOnly(0);
        assertThat(slots.getPactSlots()).isNull();
    }

    // Multiclassing: the wizard contributes 2, the fighter 0.
    @Test
    void aFighterWizardCountsOnlyTheWizardLevels() {
        SpellSlotsDTO slots = calculator.calculate(List.of(
                classEntry(CasterProgression.NONE, 6),
                classEntry(CasterProgression.FULL, 2)));

        assertThat(slots.getSlotsByLevel()).containsExactly(3, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    // The case where single-class and multiclass rules actually diverge.
    // Paladin 5 + Ranger 5 = floor(5/2) + floor(5/2) = 2 + 2 = caster 4,
    // NOT ceil(5/2) * 2 = 6. A lone Paladin 5 would be caster 3.
    @Test
    void multiclassHalfCastersRoundDownIndividually() {
        SpellSlotsDTO slots = calculator.calculate(List.of(
                classEntry(CasterProgression.HALF, 5),
                classEntry(CasterProgression.HALF, 5)));

        assertThat(slots.getSlotsByLevel()).containsExactly(4, 3, 0, 0, 0, 0, 0, 0, 0);
    }

    @Test
    void aWarlockGetsPactSlotsAndNoSharedSlots() {
        SpellSlotsDTO slots = calculator.calculate(List.of(classEntry(CasterProgression.PACT, 5)));

        assertThat(slots.getSlotsByLevel()).containsOnly(0);
        assertThat(slots.getPactSlots()).isEqualTo(2);
        assertThat(slots.getPactSlotLevel()).isEqualTo(3);
    }

    @Test
    void aTwentiethLevelWarlockGetsFourFifthLevelPactSlots() {
        SpellSlotsDTO slots = calculator.calculate(List.of(classEntry(CasterProgression.PACT, 20)));

        assertThat(slots.getPactSlots()).isEqualTo(4);
        assertThat(slots.getPactSlotLevel()).isEqualTo(5);
    }

    // Pact Magic is a separate pool: the warlock's levels must NOT raise
    // the wizard's slots.
    @Test
    void aWarlockWizardGetsTwoIndependentPools() {
        SpellSlotsDTO slots = calculator.calculate(List.of(
                classEntry(CasterProgression.PACT, 3),
                classEntry(CasterProgression.FULL, 2)));

        assertThat(slots.getSlotsByLevel()).containsExactly(3, 0, 0, 0, 0, 0, 0, 0, 0);
        assertThat(slots.getPactSlots()).isEqualTo(2);
        assertThat(slots.getPactSlotLevel()).isEqualTo(2);
    }

    // A PDF import that could not parse a level leaves it null. That must
    // not throw.
    @Test
    void aClassEntryWithNoLevelContributesNothing() {
        Class unknownLevel = classEntry(CasterProgression.FULL, 0);
        unknownLevel.setLevel(null);

        SpellSlotsDTO slots = calculator.calculate(List.of(unknownLevel));

        assertThat(slots.getSlotsByLevel()).containsOnly(0);
    }

    @Test
    void aCharacterWithNoClassesHasNoSlots() {
        assertThat(calculator.calculate(List.of()).getSlotsByLevel()).containsOnly(0);
    }

    // ---- Artificer -----------------------------------------------------
    //
    // HALF_UP's whole reason for existing is that it ignores the multiclass
    // flag, and that was asserted at exactly one data point (level 1,
    // single-classed), which is the one case that says nothing about the
    // flag.

    // Tasha's: "add half your levels (rounded up) in the artificer class"
    // -- rounded UP in the multiclass sum too, where paladin and ranger
    // round down. Artificer 3 / Wizard 3 is ceil(3/2) + 3 = caster 5.
    //
    // This is the assertion that would break if HALF_UP were ever folded
    // into HALF's branch: that would compute floor(3/2) + 3 = caster 4 and
    // produce 4,3,0 instead.
    @Test
    void aMulticlassedArtificerStillRoundsUp() {
        SpellSlotsDTO slots = calculator.calculate(List.of(
                classEntry(CasterProgression.HALF_UP, 3),
                classEntry(CasterProgression.FULL, 3)));

        assertThat(slots.getSlotsByLevel()).containsExactly(4, 3, 2, 0, 0, 0, 0, 0, 0);
    }

    // The single-class path above level 1: Artificer 5 is 4x1st and 2x2nd
    // on the Tasha's table, i.e. caster ceil(5/2) = 3.
    @Test
    void aSingleClassArtificerAboveLevelOneRoundsUp() {
        assertThat(calculator.calculate(List.of(classEntry(CasterProgression.HALF_UP, 5))).getSlotsByLevel())
                .containsExactly(4, 2, 0, 0, 0, 0, 0, 0, 0);
    }

    // ---- Third casters -------------------------------------------------
    //
    // THIRD had no coverage in the plan's test list, which left a whole
    // progression branch unasserted.

    // The PHB Eldritch Knight gains slots at fighter 3 and its table
    // matches a full caster of ceil(level/3): EK 7 is 4x1st and 2x2nd,
    // which is caster level 3.
    @Test
    void aSingleClassThirdCasterRoundsUp() {
        assertThat(calculator.calculate(List.of(classEntry(CasterProgression.THIRD, 7))).getSlotsByLevel())
                .containsExactly(4, 2, 0, 0, 0, 0, 0, 0, 0);
        assertThat(calculator.calculate(List.of(classEntry(CasterProgression.THIRD, 3))).getSlotsByLevel())
                .containsExactly(2, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    // End-to-end through the real slot path, not just the resolver in
    // isolation: a Fighter (class progression NONE) whose linked subclass is
    // an Eldritch Knight (subclass progression THIRD) must still get slots.
    // Fighter 7 / Eldritch Knight -> effective caster level ceil(7/3) = 3,
    // same PHB row as aSingleClassThirdCasterRoundsUp's level-7 case
    // (model-extensions Task 8: CasterProgressionResolver precedence).
    @Test
    void aSubclassCasterProgressionOverridesItsNonCastingClassThroughTheRealSlotPath() {
        Class eldritchKnight = classEntryWithSubclass(CasterProgression.NONE, CasterProgression.THIRD, 7);

        SpellSlotsDTO slots = calculator.calculate(List.of(eldritchKnight));

        assertThat(slots.getSlotsByLevel()).containsExactly(4, 2, 0, 0, 0, 0, 0, 0, 0);
    }

    // ceil(1/3) and ceil(2/3) are both 1, so the below-3 guard is what
    // keeps a fighter 2 from getting slots an Eldritch Knight only earns
    // at fighter 3.
    @Test
    void aSingleClassThirdCasterBelowLevelThreeHasNoSlots() {
        assertThat(calculator.calculate(List.of(classEntry(CasterProgression.THIRD, 2))).getSlotsByLevel())
                .containsOnly(0);
    }

    // Same divergence as the half casters: multiclassed third casters use
    // "a third of your levels, rounded down".
    @Test
    void multiclassThirdCastersRoundDownIndividually() {
        SpellSlotsDTO slots = calculator.calculate(List.of(
                classEntry(CasterProgression.THIRD, 7),
                classEntry(CasterProgression.THIRD, 7)));

        // floor(7/3) + floor(7/3) = 2 + 2 = caster 4, not ceil(7/3) * 2 = 6.
        assertThat(slots.getSlotsByLevel()).containsExactly(4, 3, 0, 0, 0, 0, 0, 0, 0);
    }

    // ---- Pact Magic does not trigger the multiclass table ---------------

    // PHB p.164: "Once you have the Spellcasting feature from more than one
    // class, use the rules below. If you multiclass but have the
    // Spellcasting feature from only one class, you follow the rules as
    // described in that class." The warlock's feature is Pact Magic, not
    // Spellcasting, and the warlock is absent from the multiclass sum. So a
    // Paladin 5 / Warlock 5 still has only ONE Spellcasting class and reads
    // the Paladin table: ceil(5/2) = caster 3, not floor(5/2) = 2.
    @Test
    void aPaladinWarlockStillUsesTheSingleClassHalfCasterRounding() {
        SpellSlotsDTO slots = calculator.calculate(List.of(
                classEntry(CasterProgression.HALF, 5),
                classEntry(CasterProgression.PACT, 5)));

        assertThat(slots.getSlotsByLevel()).containsExactly(4, 2, 0, 0, 0, 0, 0, 0, 0);
        assertThat(slots.getPactSlots()).isEqualTo(2);
        assertThat(slots.getPactSlotLevel()).isEqualTo(3);
    }

    // An entry whose level the PDF import could not parse contributes
    // nothing, and that must include not flipping a sibling class onto the
    // multiclass rounding -- otherwise an unreadable row would silently
    // cost a Paladin 5 a whole caster level.
    @Test
    void aSiblingWithNoLevelDoesNotChangeRounding() {
        Class unknownLevel = classEntry(CasterProgression.HALF, 0);
        unknownLevel.setLevel(null);

        SpellSlotsDTO slots = calculator.calculate(List.of(classEntry(CasterProgression.HALF, 5), unknownLevel));

        assertThat(slots.getSlotsByLevel()).containsExactly(4, 2, 0, 0, 0, 0, 0, 0, 0);
    }

    // ---- Whole-table coverage ------------------------------------------
    //
    // The per-case tests above only exercise caster levels 1-5 and 20, so a
    // wrong cell in any other row would go unnoticed. These two build the
    // expectation COLUMN-wise -- from the caster levels at which each spell
    // level's slot count ticks up -- which is a different derivation from
    // the row-wise table in the calculator, so a cell that is wrong in both
    // cannot hide.

    // For each spell level 1-9, the caster levels at which that spell
    // level's slot count reaches 1, then 2, then 3, then 4.
    private static final int[][] SLOT_COUNT_THRESHOLDS = {
            {1, 1, 2, 3},   // 1st: two at caster 1, three at 2, four at 3
            {3, 3, 4},      // 2nd: two on arrival at caster 3, three at 4
            {5, 5, 6},      // 3rd: two on arrival at caster 5, three at 6
            {7, 8, 9},      // 4th
            {9, 10, 18},    // 5th
            {11, 19},       // 6th
            {13, 20},       // 7th
            {15},           // 8th
            {17},           // 9th
    };

    @Test
    void everyCasterLevelMatchesTheFullCasterTable() {
        for (int casterLevel = 1; casterLevel <= 20; casterLevel++) {
            int[] expected = new int[9];
            for (int spellLevel = 0; spellLevel < 9; spellLevel++) {
                for (int threshold : SLOT_COUNT_THRESHOLDS[spellLevel]) {
                    if (casterLevel >= threshold) {
                        expected[spellLevel]++;
                    }
                }
            }

            assertThat(calculator.calculate(List.of(classEntry(CasterProgression.FULL, casterLevel))).getSlotsByLevel())
                    .as("full caster level %d", casterLevel)
                    .containsExactly(expected);
        }
    }

    // Pact Magic, built from its own two rules rather than a copied row:
    // the slot count ticks up at warlock 1, 2, 11 and 17, and the slot
    // level is ceil(warlockLevel / 2) capped at 5.
    @Test
    void everyWarlockLevelMatchesThePactMagicTable() {
        int[] countThresholds = {1, 2, 11, 17};

        for (int warlockLevel = 1; warlockLevel <= 20; warlockLevel++) {
            int expectedCount = 0;
            for (int threshold : countThresholds) {
                if (warlockLevel >= threshold) {
                    expectedCount++;
                }
            }
            int expectedSlotLevel = Math.min((warlockLevel + 1) / 2, 5);

            SpellSlotsDTO slots = calculator.calculate(List.of(classEntry(CasterProgression.PACT, warlockLevel)));

            assertThat(slots.getPactSlots()).as("warlock level %d slot count", warlockLevel).isEqualTo(expectedCount);
            assertThat(slots.getPactSlotLevel()).as("warlock level %d slot level", warlockLevel).isEqualTo(expectedSlotLevel);
        }
    }

    // Levels beyond 20 are not reachable in play, but an imported sheet can
    // carry anything; the tables clamp rather than throwing.
    @Test
    void levelsBeyondTwentyClampToTheTopRow() {
        SpellSlotsDTO slots = calculator.calculate(List.of(
                classEntry(CasterProgression.FULL, 25),
                classEntry(CasterProgression.PACT, 25)));

        assertThat(slots.getSlotsByLevel()).containsExactly(4, 3, 3, 3, 3, 2, 2, 1, 1);
        assertThat(slots.getPactSlots()).isEqualTo(4);
        assertThat(slots.getPactSlotLevel()).isEqualTo(5);
    }

    // ---- Highest spell level (character creation B3b, P2) ---------------

    // Rows of { class level, expected highest spell level }, each read off
    // the class's own PHB table -- the single-class rounding, whatever else
    // the character has.
    private void assertMaxSpellLevels(CasterProgression progression, int[][] rows) {
        for (int[] row : rows) {
            assertThat(calculator.maxSpellLevel(progression, row[0]))
                    .as("%s level %d", progression, row[0])
                    .isEqualTo(row[1]);
        }
    }

    @Test
    void maxSpellLevelPerProgression() {
        assertMaxSpellLevels(CasterProgression.FULL, new int[][]{{1, 1}, {2, 1}, {3, 2}, {17, 9}, {20, 9}});
        assertMaxSpellLevels(CasterProgression.HALF, new int[][]{{1, 0}, {2, 1}, {5, 2}, {20, 5}});
        assertMaxSpellLevels(CasterProgression.HALF_UP, new int[][]{{1, 1}, {20, 5}});
        assertMaxSpellLevels(CasterProgression.THIRD, new int[][]{{2, 0}, {3, 1}, {7, 2}, {20, 4}});
        // Pact Magic: the pact slot level.
        assertMaxSpellLevels(CasterProgression.PACT, new int[][]{{1, 1}, {3, 2}, {9, 5}, {20, 5}});
        assertMaxSpellLevels(CasterProgression.NONE, new int[][]{{5, 0}});

        for (CasterProgression progression : CasterProgression.values()) {
            assertThat(calculator.maxSpellLevel(progression, 0)).as("%s level 0", progression).isZero();
            // An imported sheet can carry any level: the answer stops at 20.
            assertThat(calculator.maxSpellLevel(progression, 25))
                    .as("%s level 25", progression)
                    .isEqualTo(calculator.maxSpellLevel(progression, 20));
        }
    }
}
