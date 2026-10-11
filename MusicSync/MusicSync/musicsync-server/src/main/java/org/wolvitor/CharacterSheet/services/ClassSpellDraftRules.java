package org.wolvitor.CharacterSheet.services;

import org.wolvitor.CharacterSheet.entities.CharacterSpell;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.dtos.CharacterSheet.DraftFieldErrorDTO;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Character creation B3b: the rules for the spells a class entry chooses in
// the editor (the spec's validation table). BLOCK NEW, KEEP EXISTING (T9): a
// spell among the entry's stored chosen spells is never checked, whatever
// rule it breaks; only the ids that are new to the entry are. The messages
// are mirrored verbatim by the frontend.
public final class ClassSpellDraftRules {

    private static final String SPELLS = "SPELLS";

    private ClassSpellDraftRules() {
    }

    // What the checks need about one entry, independent of JPA so the tests
    // stay small. index: the entry's position in the draft's classes.
    // className: the entry's class; listClassName: the class whose spell list
    // it chooses from (differs for a casting subclass that names a list).
    // castsOrHasStored (P3): the entry gets a spell block. hasCantrips: false
    // only for a KNOWN cantrip number of 0. storedChosen: the
    // entry's chosen spells before this save (empty on create). draftSpellIds
    // null: the entry sends no list -- its stored spells stay and nothing is
    // checked; the other fields are then only read for className/storedChosen.
    public record EntrySpells(int index, String className, String listClassName, boolean castsOrHasStored,
                              Set<Long> listSpellIds, int maxSpellLevel, boolean hasCantrips,
                              Set<Long> storedChosen, List<Long> draftSpellIds) {
    }

    // Checks 1 to 5: one error per new spell (the first failing check), in
    // the order of the entries and of each entry's list.
    // chosenElsewhereOutsideTheDraft: spell id -> the name of the class it is
    // chosen through outside the draft's entries ("" = without a class); see
    // chosenOutsideLinkedClasses.
    public static List<DraftFieldErrorDTO> problems(List<EntrySpells> entries, Map<Long, Spell> visibleSpells,
                                                    Map<Long, String> chosenElsewhereOutsideTheDraft) {
        List<DraftFieldErrorDTO> errors = new ArrayList<>();
        for (EntrySpells entry : entries) {
            if (entry.draftSpellIds() == null) {
                continue;   // T13
            }
            String field = "classes[" + entry.index() + "].spells";
            if (!entry.castsOrHasStored()) {
                if (!entry.draftSpellIds().isEmpty()) {
                    errors.add(new DraftFieldErrorDTO(SPELLS, field, "This class can't choose spells."));
                }
                continue;
            }
            for (Long spellId : new LinkedHashSet<>(entry.draftSpellIds())) {
                // A null id is never stored (and Set.of rejects contains(null));
                // it is reported as an unknown spell, field "...spells[null]".
                if (spellId != null && entry.storedChosen().contains(spellId)) {
                    continue;   // T9: existing spells stay
                }
                String message = problem(entry, spellId, entries, visibleSpells, chosenElsewhereOutsideTheDraft);
                if (message != null) {
                    errors.add(new DraftFieldErrorDTO(SPELLS, field + "[" + spellId + "]", message));
                }
            }
        }
        return errors;
    }

    // The first failing check of a spell that is new to the entry, or null.
    private static String problem(EntrySpells entry, Long spellId, List<EntrySpells> entries,
                                  Map<Long, Spell> visibleSpells, Map<Long, String> chosenElsewhereOutsideTheDraft) {
        Spell spell = spellId == null ? null : visibleSpells.get(spellId);
        if (spell == null) {
            return "Unknown spell.";
        }
        if (entry.draftSpellIds().stream().filter(spellId::equals).count() > 1) {
            return "This is already chosen.";
        }
        String elsewhere = chosenElsewhere(entry, spellId, entries, chosenElsewhereOutsideTheDraft);
        if (elsewhere != null) {
            return elsewhere.isEmpty() ? "Already chosen without a class."
                    : "Already chosen through " + elsewhere + ".";
        }
        if (!entry.listSpellIds().contains(spellId)) {
            // The class whose list applies, e.g. Wizard for an Eldritch Knight.
            return "Not on the " + entry.listClassName() + " spell list.";
        }
        if (spell.getLevel() == 0) {
            return entry.hasCantrips() ? null : entry.className() + " has no cantrips.";
        }
        return spell.getLevel() <= entry.maxSpellLevel() ? null
                : entry.className() + " can't cast level " + spell.getLevel() + " spells yet.";
    }

    // T8: the class another entry chooses the spell through -- in its list,
    // or among its stored spells when it sends no list (they stay) -- else
    // what is chosen outside the draft's entries. Null when it is free.
    private static String chosenElsewhere(EntrySpells entry, Long spellId, List<EntrySpells> entries,
                                          Map<Long, String> chosenElsewhereOutsideTheDraft) {
        for (EntrySpells other : entries) {
            if (other == entry) {
                continue;
            }
            boolean chosen = other.draftSpellIds() == null ? other.storedChosen().contains(spellId)
                    : other.draftSpellIds().contains(spellId);
            if (chosen) {
                return other.className();
            }
        }
        return chosenElsewhereOutsideTheDraft.get(spellId);
    }

    // Check 6 (T7), cantrips and spells separately: an error when the list
    // holds more of a kind than the entry's number AND at least one of that
    // kind is new -- being over through existing spells alone never blocks. A
    // null maximum is unknown, so no limit. Run on the saved character's
    // numbers, after the draft is applied. `spells` must hold the stored AND
    // the new spells of the list: an id missing from it is not counted.
    public static List<DraftFieldErrorDTO> countProblems(int index, List<Long> draftSpellIds, Set<Long> storedChosen,
                                                         Map<Long, Spell> spells, Integer maxCantrips,
                                                         Integer maxSpells) {
        List<DraftFieldErrorDTO> errors = new ArrayList<>();
        if (draftSpellIds == null) {
            return errors;
        }
        int cantrips = 0;
        int leveled = 0;
        boolean newCantrip = false;
        boolean newLeveled = false;
        for (Long spellId : new LinkedHashSet<>(draftSpellIds)) {
            Spell spell = spellId == null ? null : spells.get(spellId);
            if (spell == null) {
                continue;
            }
            boolean isNew = !storedChosen.contains(spellId);
            if (spell.getLevel() == 0) {
                cantrips++;
                newCantrip |= isNew;
            } else {
                leveled++;
                newLeveled |= isNew;
            }
        }
        String field = "classes[" + index + "].spells";
        if (maxCantrips != null && newCantrip && cantrips > maxCantrips) {
            errors.add(new DraftFieldErrorDTO(SPELLS, field,
                    "Too many cantrips: " + cantrips + " of " + maxCantrips + "."));
        }
        if (maxSpells != null && newLeveled && leveled > maxSpells) {
            errors.add(new DraftFieldErrorDTO(SPELLS, field,
                    "Too many spells: " + leveled + " of " + maxSpells + "."));
        }
        return errors;
    }

    // T3/P7: the id of the class a stored chosen spell belongs to -- a
    // switched-on row of a linked class entry. Null for every row the editor
    // does not manage as a class's spell (T4): switched off, without a class
    // entry, or on an unlinked one.
    public static Long chosenThroughClassId(CharacterSpell row) {
        Class entry = row.getCharacterClass();
        if (!row.isPrepared() || entry == null || entry.getLinkedClass() == null) {
            return null;
        }
        return entry.getLinkedClass().getId();
    }

    // The spell ids of a character's rows chosen through this class. A
    // character with two stored entries of one class (only an import can make
    // one) gets the union of both entries' spells, on purpose: the baseline
    // follows the class id (P7), so none of them is treated as new.
    public static Set<Long> storedChosen(List<CharacterSpell> rows, Long classId) {
        Set<Long> ids = new LinkedHashSet<>();
        for (CharacterSpell row : rows) {
            if (classId != null && classId.equals(chosenThroughClassId(row))) {
                ids.add(row.getSpell().getId());
            }
        }
        return ids;
    }

    // T8: the chosen spells the editor does not manage but that stay whatever
    // the draft says -- switched-on rows without a class entry ("") or on an
    // unlinked class entry (that entry's name). Spell id -> name, in row
    // order; the first row of a spell names it. The validator's check 3 and
    // the editor data (spellsChosenElsewhere) both read this.
    public static Map<Long, String> chosenOutsideLinkedClasses(List<CharacterSpell> rows) {
        Map<Long, String> chosen = new LinkedHashMap<>();
        for (CharacterSpell row : rows) {
            Class entry = row.getCharacterClass();
            if (!row.isPrepared() || (entry != null && entry.getLinkedClass() != null)) {
                continue;
            }
            chosen.putIfAbsent(row.getSpell().getId(), entry == null || entry.getName() == null ? "" : entry.getName());
        }
        return chosen;
    }
}
