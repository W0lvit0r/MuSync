package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.services.ClassSpellDraftRules.EntrySpells;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.dtos.CharacterSheet.DraftFieldErrorDTO;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

// Character creation B3b: the rules for the spells a class entry chooses in
// the editor. The owner's ruling these tests protect: BLOCK NEW, KEEP
// EXISTING -- a spell the entry already had is never rejected.
class ClassSpellDraftRulesTest {

    private static final long LIGHT = 1;        // cantrip
    private static final long SHIELD = 2;       // level 1
    private static final long WEB = 3;          // level 2
    private static final long FIREBALL = 4;     // level 3
    private static final long BLESS = 5;        // level 1
    private static final long MAGE_HAND = 6;    // cantrip
    private static final long PRESTO = 7;       // cantrip
    private static final long MENDING = 8;      // cantrip
    private static final long UNKNOWN = 99;

    private static final Map<Long, Spell> SPELLS = new HashMap<>();

    static {
        put(LIGHT, 0);
        put(SHIELD, 1);
        put(WEB, 2);
        put(FIREBALL, 3);
        put(BLESS, 1);
        put(MAGE_HAND, 0);
        put(PRESTO, 0);
        put(MENDING, 0);
    }

    private static void put(long id, int level) {
        Spell spell = new Spell();
        spell.setId(id);
        spell.setLevel(level);
        SPELLS.put(id, spell);
    }

    // A level 3 wizard: cantrips, spells up to level 2, everything but Bless on its list.
    private static EntrySpells wizard(int index, Set<Long> storedChosen, Long... draft) {
        return new EntrySpells(index, "Wizard", "Wizard", true,
                Set.of(LIGHT, SHIELD, WEB, FIREBALL, MAGE_HAND, PRESTO, MENDING), 2, true,
                storedChosen, draft == null ? null : Arrays.asList(draft));
    }

    private static EntrySpells cleric(int index, Set<Long> storedChosen, Long... draft) {
        return new EntrySpells(index, "Cleric", "Cleric", true, Set.of(LIGHT, BLESS, SHIELD), 2, true,
                storedChosen, draft == null ? null : Arrays.asList(draft));
    }

    private static List<DraftFieldErrorDTO> problems(EntrySpells... entries) {
        return ClassSpellDraftRules.problems(List.of(entries), SPELLS, Map.of());
    }

    private static void assertSingle(List<DraftFieldErrorDTO> errors, String field, String message) {
        assertThat(errors).hasSize(1);
        assertThat(errors.get(0).getTab()).isEqualTo("SPELLS");
        assertThat(errors.get(0).getField()).isEqualTo(field);
        assertThat(errors.get(0).getMessage()).isEqualTo(message);
    }

    @Test
    void spellsThatFitAreFine() {
        assertThat(problems(wizard(0, Set.of(), LIGHT, SHIELD, WEB))).isEmpty();
    }

    // Check 1.
    @Test
    void unknownSpell() {
        assertSingle(problems(wizard(0, Set.of(), LIGHT, UNKNOWN)), "classes[0].spells[99]", "Unknown spell.");
    }

    // Check 2: one error for the spell, however often it is listed.
    @Test
    void listedTwice() {
        assertSingle(problems(wizard(0, Set.of(), SHIELD, LIGHT, SHIELD, SHIELD)),
                "classes[0].spells[2]", "This is already chosen.");
    }

    // Check 3 (T8), from all three sources.
    @Test
    void alreadyChosenElsewhere() {
        // Another entry's draft list: both entries add it, both are told.
        List<DraftFieldErrorDTO> both = problems(wizard(0, Set.of(), SHIELD), cleric(1, Set.of(), SHIELD));
        assertThat(both).extracting(DraftFieldErrorDTO::getField, DraftFieldErrorDTO::getMessage)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("classes[0].spells[2]", "Already chosen through Cleric."),
                        org.assertj.core.groups.Tuple.tuple("classes[1].spells[2]", "Already chosen through Wizard."));

        // The other entry keeps it as an existing spell: only the new one is an error.
        assertSingle(problems(wizard(0, Set.of(), SHIELD), cleric(1, Set.of(SHIELD), SHIELD)),
                "classes[0].spells[2]", "Already chosen through Cleric.");

        // A stored spell of an entry that sends no list stays, so it counts.
        assertSingle(problems(wizard(0, Set.of(), SHIELD), cleric(1, Set.of(SHIELD), (Long[]) null)),
                "classes[0].spells[2]", "Already chosen through Cleric.");

        // A stored spell the other entry's list no longer names is being removed there.
        assertThat(problems(wizard(0, Set.of(), SHIELD), cleric(1, Set.of(SHIELD), LIGHT))).isEmpty();

        // A stored chosen row without a class.
        assertSingle(ClassSpellDraftRules.problems(List.of(wizard(0, Set.of(), SHIELD)), SPELLS, Map.of(SHIELD, "")),
                "classes[0].spells[2]", "Already chosen without a class.");
    }

    // Check 4.
    @Test
    void notOnTheClassList() {
        assertSingle(problems(wizard(0, Set.of(), BLESS)), "classes[0].spells[5]", "Not on the Wizard spell list.");
    }

    // Check 5, spells of level 1+.
    @Test
    void spellLevelTheClassCantCastYet() {
        assertSingle(problems(wizard(2, Set.of(), WEB, FIREBALL)),
                "classes[2].spells[4]", "Wizard can't cast level 3 spells yet.");
    }

    // Check 5, cantrips.
    @Test
    void cantripNeedsACantripNumber() {
        EntrySpells paladin = new EntrySpells(0, "Paladin", "Paladin", true, Set.of(LIGHT, BLESS), 1, false,
                Set.of(), List.of(BLESS, LIGHT));

        assertSingle(problems(paladin), "classes[0].spells[1]", "Paladin has no cantrips.");
    }

    // R1: check 4 names the class whose list applies (the list a casting
    // subclass names); check 5 names the entry's own class.
    @Test
    void theListMessageNamesTheListClass() {
        // An Eldritch Knight: a fighter entry choosing from the wizard list.
        EntrySpells knight = new EntrySpells(0, "Fighter", "Wizard", true, Set.of(LIGHT, SHIELD, WEB), 1, false,
                Set.of(), List.of(BLESS, WEB, LIGHT, SHIELD));

        assertThat(problems(knight)).extracting(DraftFieldErrorDTO::getField, DraftFieldErrorDTO::getMessage)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("classes[0].spells[5]", "Not on the Wizard spell list."),
                        org.assertj.core.groups.Tuple.tuple("classes[0].spells[3]",
                                "Fighter can't cast level 2 spells yet."),
                        org.assertj.core.groups.Tuple.tuple("classes[0].spells[1]", "Fighter has no cantrips."));
        // Chosen elsewhere names the entry's class, not its list class.
        assertSingle(problems(wizard(0, Set.of(), SHIELD), new EntrySpells(1, "Fighter", "Wizard", true,
                        Set.of(SHIELD), 1, false, Set.of(SHIELD), List.of(SHIELD))),
                "classes[0].spells[2]", "Already chosen through Fighter.");
    }

    // A null id in the list is an unknown spell, whatever set type the
    // caller passes for the stored spells (Set.of rejects contains(null)).
    @Test
    void nullSpellIdIsUnknown() {
        assertSingle(problems(wizard(0, Set.of(SHIELD), null, SHIELD, LIGHT), cleric(1, Set.of(BLESS), BLESS)),
                "classes[0].spells[null]", "Unknown spell.");
        // One error, however often null is listed.
        assertSingle(problems(wizard(0, Set.of(), null, null)), "classes[0].spells[null]", "Unknown spell.");
    }

    // A chosen row on an unlinked class entry is named after that entry.
    @Test
    void chosenThroughAnUnlinkedEntryNamesIt() {
        assertSingle(ClassSpellDraftRules.problems(List.of(wizard(0, Set.of(), SHIELD)), SPELLS,
                        Map.of(SHIELD, "Mystic")),
                "classes[0].spells[2]", "Already chosen through Mystic.");
    }

    @Test
    void existingRuleBreakersAreKept() {
        // Stored: Bless (off the wizard list), Fireball (too high) and Shield,
        // which the cleric also keeps.
        EntrySpells wizard = wizard(0, Set.of(BLESS, FIREBALL, SHIELD), BLESS, FIREBALL, SHIELD, LIGHT);
        EntrySpells cleric = cleric(1, Set.of(SHIELD), SHIELD);

        assertThat(ClassSpellDraftRules.problems(List.of(wizard, cleric), SPELLS, Map.of(BLESS, ""))).isEmpty();
    }

    // A stored spell is exempt even when it is listed twice, has become
    // unknown, or sits on a class that no longer has cantrips.
    @Test
    void existingSpellsAreNeverChecked() {
        EntrySpells paladin = new EntrySpells(0, "Paladin", "Paladin", true, Set.of(), 0, false,
                Set.of(LIGHT, UNKNOWN), List.of(LIGHT, LIGHT, UNKNOWN));

        assertThat(problems(paladin)).isEmpty();
    }

    @Test
    void orderOfChecks() {
        // Fireball: chosen through the cleric (3), off the list (4), too high (5).
        EntrySpells wizard = new EntrySpells(0, "Wizard", "Wizard", true, Set.of(LIGHT), 2, true, Set.of(),
                List.of(FIREBALL));

        assertSingle(problems(wizard, cleric(1, Set.of(FIREBALL), FIREBALL)),
                "classes[0].spells[4]", "Already chosen through Cleric.");
        // 4 before 5.
        assertSingle(problems(wizard), "classes[0].spells[4]", "Not on the Wizard spell list.");
        // 2 before 3.
        assertSingle(problems(wizard(0, Set.of(), SHIELD, SHIELD), cleric(1, Set.of(SHIELD), SHIELD)),
                "classes[0].spells[2]", "This is already chosen.");
        // 1 before 2.
        assertSingle(problems(wizard(0, Set.of(), UNKNOWN, UNKNOWN)), "classes[0].spells[99]", "Unknown spell.");
    }

    @Test
    void entryThatCantCastCarriesNoSpells() {
        EntrySpells fighter = new EntrySpells(1, "Fighter", "Fighter", false, Set.of(), 0, false, Set.of(),
                List.of(SHIELD, LIGHT));
        EntrySpells empty = new EntrySpells(1, "Fighter", "Fighter", false, Set.of(), 0, false, Set.of(), List.of());

        assertSingle(problems(wizard(0, Set.of()), fighter), "classes[1].spells", "This class can't choose spells.");
        assertThat(problems(empty)).isEmpty();
    }

    @Test
    void nullListIsSkipped() {
        EntrySpells fighter = new EntrySpells(0, "Fighter", "Fighter", false, Set.of(), 0, false, Set.of(), null);

        assertThat(problems(fighter, wizard(1, Set.of(), (Long[]) null))).isEmpty();
    }

    @Test
    void errorsFollowTheEntriesAndTheirLists() {
        List<DraftFieldErrorDTO> errors = problems(wizard(0, Set.of(), FIREBALL, BLESS), cleric(1, Set.of(), WEB));

        assertThat(errors).extracting(DraftFieldErrorDTO::getField)
                .containsExactly("classes[0].spells[4]", "classes[0].spells[5]", "classes[1].spells[3]");
    }

    // Check 6 (Task 6 calls it after the draft is applied).
    @Test
    void countProblems() {
        // Over only through stored spells: nothing new, nothing blocks.
        assertThat(ClassSpellDraftRules.countProblems(0, List.of(LIGHT, MAGE_HAND, PRESTO, MENDING, SHIELD, WEB),
                Set.of(LIGHT, MAGE_HAND, PRESTO, MENDING, SHIELD, WEB), SPELLS, 3, 1)).isEmpty();

        // Over with one new cantrip.
        assertSingle(ClassSpellDraftRules.countProblems(1, List.of(LIGHT, MAGE_HAND, PRESTO, MENDING),
                        Set.of(LIGHT, MAGE_HAND, PRESTO), SPELLS, 3, 4),
                "classes[1].spells", "Too many cantrips: 4 of 3.");

        // An unknown maximum is no limit.
        assertThat(ClassSpellDraftRules.countProblems(0, List.of(LIGHT, MAGE_HAND, PRESTO, MENDING, SHIELD, WEB),
                Set.of(), SPELLS, null, null)).isEmpty();

        // Cantrips and spells are judged separately: a new spell does not
        // make the stored cantrips an error, and the other way round.
        assertThat(ClassSpellDraftRules.countProblems(0, List.of(LIGHT, MAGE_HAND, PRESTO, MENDING, SHIELD),
                Set.of(LIGHT, MAGE_HAND, PRESTO, MENDING), SPELLS, 3, 1)).isEmpty();
        assertSingle(ClassSpellDraftRules.countProblems(0, List.of(LIGHT, MAGE_HAND, SHIELD, WEB, FIREBALL),
                        Set.of(SHIELD, WEB), SPELLS, 3, 2),
                "classes[0].spells", "Too many spells: 3 of 2.");
        assertThat(ClassSpellDraftRules.countProblems(0, List.of(LIGHT, MAGE_HAND, PRESTO, MENDING, SHIELD, WEB),
                        Set.of(), SPELLS, 3, 1))
                .extracting(DraftFieldErrorDTO::getMessage)
                .containsExactly("Too many cantrips: 4 of 3.", "Too many spells: 2 of 1.");

        // At the number, and no list at all.
        assertThat(ClassSpellDraftRules.countProblems(0, List.of(LIGHT, MAGE_HAND, PRESTO, SHIELD),
                Set.of(), SPELLS, 3, 1)).isEmpty();
        assertThat(ClassSpellDraftRules.countProblems(0, null, Set.of(), SPELLS, 0, 0)).isEmpty();
    }
}
