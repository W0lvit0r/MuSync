package org.wolvitor.CharacterSheet.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.wolvitor.CharacterSheet.derived.DerivedSheet;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;
import org.wolvitor.CharacterSheet.repos.ClassSpellBudgetRepository;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Spells.services.ClassSpellLists;
import org.wolvitor.dtos.CharacterSheet.SpellBudgetDTO;

import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

// Character creation B3b: the ONE answer to what a class entry may choose --
// the spells on its list, the highest spell level it casts, and how many
// cantrips and spells it may have. The draft validator and the save ask here.
// The editor catalogue (CharacterCatalogService) does not: it builds its
// per-level number tables from rows it reads in bulk, with the same parts --
// the row choice (rowFor below), SpellBudgetCalculator.formulaOf, the
// progression rule of CasterProgressionResolver and
// SpellSlotCalculator.maxSpellLevel. CharacterCatalogServiceTest
// (catalogueNumbersAreTheServersNumbers) holds the two together.
//
// Nothing here reads the entry's id or its character, so a TRANSIENT entry
// (linked class, linked subclass, level) built from a draft gets the same
// answers as a stored one. The rules themselves stay where they were: the
// budget in SpellBudgetCalculator, the slot tables in SpellSlotCalculator, the
// lists in ClassSpellLists.
@Component
@RequiredArgsConstructor
public class ClassSpellRules {

    private final ClassSpellLists classSpellLists;
    private final ClassSpellBudgetRepository classSpellBudgetRepository;
    private final SpellBudgetCalculator spellBudgetCalculator;
    private final SpellSlotCalculator spellSlotCalculator;
    private final CasterProgressionResolver progressionResolver;

    // The numbers of one class entry. cantrips/spells null = unknown (no
    // limit). `formula` is true for a class that computes its spell count
    // (ability modifier + level) instead of reading it from the table.
    public record Limits(Integer cantrips, Integer spells, boolean formula, int maxSpellLevel) {
        public boolean casts() {
            return (cantrips != null && cantrips > 0) || maxSpellLevel > 0;
        }
    }

    // The entry's numbers on this sheet: a formula class's spell count uses
    // the derived modifier of its spellcasting ability.
    public Limits limits(DerivedSheet sheet, Class entry) {
        SpellBudgetDTO budget = spellBudgetCalculator.calculate(sheet, entry, budgetRow(entry));
        return new Limits(budget.getMaxCantrips(), budget.getMaxSpells(), budget.isPrepared(), maxSpellLevel(entry));
    }

    // The entry's numbers without a sheet: what the tables alone say. A
    // formula class's spell count needs the character's modifier, so it stays
    // null here.
    public Limits tableLimits(Class entry) {
        return limits(null, entry);
    }

    // P2: the highest spell level the entry casts at its level, read off its
    // own class table whatever else the character has. 0 for an unlinked
    // entry, a non-caster, or a level the import could not read.
    public int maxSpellLevel(Class entry) {
        Integer level = entry.getLevel();
        return level == null ? 0 : spellSlotCalculator.maxSpellLevel(progressionResolver.resolve(entry), level);
    }

    // T5/P1: every spell on the entry's lists in this campaign -- the seeded
    // standard list plus the DM's own, of the subclass's spell list class when
    // the subclass casts and names one, else of the linked class.
    public Set<Long> listSpellIds(Long campaignId, Class entry) {
        return classSpellLists.spellIdsOf(campaignId, classSpellLists.listClassIds(entry));
    }

    // The class whose list listSpellIds reads (ClassSpellLists.listClass):
    // the one the spell messages name. Null for an unlinked entry.
    public CharacterClass listClass(Class entry) {
        return classSpellLists.listClass(entry);
    }

    // The same selection rule as SpellbookAssembler.resolveBudget: an entry
    // with a linked subclass reads that subclass's row for the level when one
    // exists (looked up by subclass id alone, see there), else the class's own
    // (subclass IS NULL) row. Null when the entry is unlinked, has no level,
    // or no row exists. At most two statements.
    public ClassSpellBudget budgetRow(Class entry) {
        if (entry.getLinkedClass() == null || entry.getLinkedClass().getId() == null || entry.getLevel() == null) {
            return null;
        }
        List<Integer> level = List.of(entry.getLevel());
        Subclass subclass = entry.getLinkedSubclass();
        ClassSpellBudget subclassRow = subclass == null || subclass.getId() == null ? null
                : classSpellBudgetRepository.findBySubclass_IdInAndClassLevelIn(List.of(subclass.getId()), level)
                        .stream().findFirst().orElse(null);
        // The finder also returns the subclass-scoped rows stored under the
        // class; those never answer for the class itself.
        return rowFor(subclassRow, () -> classSpellBudgetRepository
                .findByCharacterClass_IdInAndClassLevelIn(List.of(entry.getLinkedClass().getId()), level).stream()
                .filter(row -> row.getSubclass() == null)
                .findFirst()
                .orElse(null));
    }

    // The ONE row choice for a class level: the subclass's row, else the
    // class's own (subclass IS NULL) row. budgetRow reads its rows one level
    // at a time, the catalogue (CharacterCatalogService) reads them all at
    // once; both choose here, so the numbers the editor shows are the numbers
    // the save enforces. The class's row is only asked for when needed.
    static ClassSpellBudget rowFor(ClassSpellBudget subclassRow, Supplier<ClassSpellBudget> classOwnRow) {
        return subclassRow != null ? subclassRow : classOwnRow.get();
    }
}
