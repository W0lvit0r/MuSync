package org.wolvitor.CharacterSheet.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterSpell;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.ClassDefinition;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;
import org.wolvitor.CharacterSheet.entities.SpellClass;
import org.wolvitor.CharacterSheet.repos.CharacterClassEntryRepository;
import org.wolvitor.CharacterSheet.repos.CharacterSpellRepository;
import org.wolvitor.CharacterSheet.repos.ClassSpellBudgetRepository;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.repos.ClassSpellRow;
import org.wolvitor.Spells.repos.SpellListRepository;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.Spells.services.SpellManagementService;
import org.wolvitor.Spells.services.SpellUpcastResolver;
import org.wolvitor.common.entitites.User;
import org.wolvitor.dtos.CharacterSheet.SpellbookClassDTO;
import org.wolvitor.dtos.CharacterSheet.SpellbookDTO;
import org.wolvitor.dtos.CharacterSheet.SpellbookEntryDTO;
import org.wolvitor.enums.CasterProgression;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

// Assembles the whole Spells tab of a character sheet from the nine
// derivations that precede it: slots, per-class budgets, per-class
// spellcasting values, the campaign's spell lists and the character's own
// prepared rows.
//
// Two rules this class exists to keep in ONE place:
//
//   1. `caster` is false only when every class entry resolves to NONE. The
//      frontend hides the Spells buttons on that flag alone.
//   2. Budgets, DCs and prepared counts are PER CLASS ENTRY and are never
//      summed across the character. A Cleric 3 / Wizard 3 with two prepared
//      cleric spells and one prepared wizard spell reports 2 and 1, not 3
//      and 3.
//
// Statement count is constant: it does not grow with the number of spells,
// nor with the number of class entries. See SpellbookQueryCountTest, which
// fails if either of those regresses.
@Service
@RequiredArgsConstructor
public class SpellbookAssembler {

    private final CharacterClassEntryRepository classEntryRepository;
    private final CharacterSpellRepository characterSpellRepository;
    private final SpellListRepository spellListRepository;
    private final SpellRepository spellRepository;
    private final ClassSpellBudgetRepository classSpellBudgetRepository;
    private final CasterProgressionResolver progressionResolver;
    private final SpellSlotCalculator spellSlotCalculator;
    private final SpellBudgetCalculator spellBudgetCalculator;
    private final SpellcastingCalculator spellcastingCalculator;
    private final SpellUpcastResolver spellUpcastResolver;

    // Class entry first, then the spell's own order -- the same ordering
    // the spell routes use (level, then name, then id). Applied to both
    // lists so the frontend can group by class without sorting again.
    private static final Comparator<SpellbookEntryDTO> ENTRY_ORDER = Comparator
            .comparing(SpellbookEntryDTO::getClassId, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparingInt(entry -> entry.getSpell().getLevel())
            .thenComparing(entry -> entry.getSpell().getName(),
                    Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
            .thenComparing(entry -> entry.getSpell().getId(), Comparator.nullsLast(Comparator.naturalOrder()));

    // A spell prepared through one class entry. The pair, never the spell
    // alone: the same spell prepared through the Cleric is not prepared
    // through the Wizard.
    private record PreparedKey(Long classId, Long spellId) {
    }

    // Who the trail can name, fixed once per read. `dm` is the campaign's
    // owner as already loaded with the campaign (SpellbookService) -- NOT
    // looked up here, and never resolved per entry: an editor id is matched
    // against it in memory, and an id it does not match renders no name.
    // Campaign.users is deliberately not consulted -- it is a lazy
    // collection, and the only non-owner who can write a character's spells
    // today is the DM.
    private record TrailContext(Long characterOwnerId, User dm) {
    }

    // `dm` may be null (a campaign with no owner): every non-owner edit
    // then renders with no name.
    public SpellbookDTO assemble(Character character, User dm) {
        TrailContext trail = new TrailContext(character.getOwnerId(), dm);
        List<Class> classEntries = classEntryRepository.findEntriesWithSpellcasting(character.getId());
        List<Class> casterEntries = classEntries.stream()
                .filter(entry -> progressionResolver.resolve(entry) != CasterProgression.NONE)
                .toList();
        // Every one of the character's rows, prepared or not -- ONE query,
        // fetch-joined the same way the old prepared-only query was. Split
        // here, once, rather than re-filtering per caller: classDtos,
        // preparedEntries and the `prepared` flag on list-backed available
        // entries all need PREPARED rows only (see each's own comment for
        // why an inflated count or a falsely-checked box would be worse
        // than the bug this task fixes); the unlisted bucket below is the
        // one consumer that needs the unprepared rows too.
        List<CharacterSpell> allRows = characterSpellRepository.findByCharacterIdWithSpells(character.getId());
        List<CharacterSpell> preparedRows = allRows.stream().filter(CharacterSpell::isPrepared).toList();

        int characterLevel = characterLevel(classEntries);
        SpellbookDTO book = new SpellbookDTO();
        book.setSlots(spellSlotCalculator.calculate(classEntries));
        // The one place the rule lives. Note it is independent of whether
        // any spell list matched: a caster whose DM has not built a list
        // yet is still a caster, with an empty `available`.
        book.setCaster(!casterEntries.isEmpty());
        book.setClasses(classDtos(character, casterEntries, preparedRows));
        book.setPrepared(preparedEntries(preparedRows, characterLevel, trail));
        book.setAvailable(availableEntries(character, casterEntries, preparedRows, allRows, characterLevel, trail));
        return book;
    }

    // --- classes ---------------------------------------------------------

    private List<SpellbookClassDTO> classDtos(Character character, List<Class> casterEntries,
                                              List<CharacterSpell> preparedRows) {
        Map<BudgetKey, ClassSpellBudget> budgets = budgetRows(casterEntries);
        List<SpellbookClassDTO> dtos = new ArrayList<>();
        for (Class entry : casterEntries) {
            SpellClass spellClass = spellClassOf(entry);
            SpellbookClassDTO dto = new SpellbookClassDTO();
            dto.setClassId(entry.getId());
            dto.setClassName(nameOf(entry));
            dto.setSpellcastingAbility(spellClass == null ? null : spellClass.getSpellcastingAbility());
            dto.setSpellcasting(spellcastingCalculator.calculate(character, spellClass));
            // Map.of().get(null) throws, so an entry with no class
            // definition or no readable level never reaches the map -- its
            // budget is simply unknown.
            BudgetKey budgetKey = budgetKeyOf(entry);
            dto.setBudget(spellBudgetCalculator.calculate(character, entry,
                    budgetKey == null ? null : budgets.get(budgetKey)));
            dto.setPreparedCantrips(countPrepared(preparedRows, entry, true));
            dto.setPreparedSpells(countPrepared(preparedRows, entry, false));
            dtos.add(dto);
        }
        return dtos;
    }

    // Cantrips (level 0) are counted apart from levelled spells because
    // they are budgeted apart, and both are counted through THIS class
    // entry only.
    private static int countPrepared(List<CharacterSpell> preparedRows, Class entry, boolean cantrips) {
        return (int) preparedRows.stream()
                .filter(row -> row.getCharacterClass() != null
                        && Objects.equals(row.getCharacterClass().getId(), entry.getId()))
                .filter(row -> (row.getSpell().getLevel() == 0) == cantrips)
                .count();
    }

    private record BudgetKey(Long classDefinitionId, int classLevel) {
    }

    private static BudgetKey budgetKeyOf(Class entry) {
        if (entry.getClassDefinition() == null || entry.getLevel() == null) {
            return null;
        }
        return new BudgetKey(entry.getClassDefinition().getId(), entry.getLevel());
    }

    // One query for every class entry's budget row. The repository returns
    // the cross product of the definitions and the levels asked for, so the
    // map is keyed by the PAIR -- keying by definition alone would let a
    // Cleric 3 / Bard 2 read the cleric's level-2 row as the cleric's
    // budget.
    private Map<BudgetKey, ClassSpellBudget> budgetRows(List<Class> casterEntries) {
        Set<Long> definitionIds = casterEntries.stream()
                .map(Class::getClassDefinition)
                .filter(Objects::nonNull)
                .map(ClassDefinition::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Set<Integer> levels = casterEntries.stream()
                .map(Class::getLevel)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (definitionIds.isEmpty() || levels.isEmpty()) {
            return Map.of();
        }
        Map<BudgetKey, ClassSpellBudget> byKey = new LinkedHashMap<>();
        for (ClassSpellBudget row : classSpellBudgetRepository
                .findByClassDefinition_IdInAndClassLevelIn(definitionIds, levels)) {
            if (row.getClassDefinition() != null) {
                byKey.put(new BudgetKey(row.getClassDefinition().getId(), row.getClassLevel()), row);
            }
        }
        return byKey;
    }

    // --- prepared --------------------------------------------------------

    // Every prepared row is listed, including one whose class link is null
    // (a row imported before that column existed). Dropping it would make a
    // spell the player prepared disappear from their own spellbook.
    private List<SpellbookEntryDTO> preparedEntries(List<CharacterSpell> preparedRows, int characterLevel,
                                                    TrailContext trail) {
        return preparedRows.stream()
                // The list/row distinction is meaningless here -- every
                // entry in `prepared` is prepared, full stop -- so it is
                // always reported list-backed (false, the marker's default).
                .map(row -> withTrail(entry(row.getSpell(), row.getCharacterClass(), true, characterLevel, false),
                        row, trail))
                .sorted(ENTRY_ORDER)
                .toList();
    }

    // --- available -------------------------------------------------------

    // The intersection of the campaign's spell lists with this character's
    // classes, reached both ways a SpellList can name a class, PLUS a
    // second, separately-marked source: spells the character has a row for
    // -- prepared or not -- that no reachable list contains at all (an
    // import, a DM grant, a list the DM later deleted). That second source
    // is what makes such a spell reachable again after the player
    // unprepares it: it was already visible in `prepared` while prepared
    // (see preparedEntries), and unpreparing never deletes the row (PATCH
    // .../spells/{id} only flips the flag) -- without this bucket, the row
    // would still exist but nothing on the sheet could reach it again.
    //
    // De-duplication is BY (class entry, spell): a spell on two of the
    // character's lists is one entry for that class, and a spell on two
    // DIFFERENT classes' lists is one entry for each of them -- they are
    // two different books, with two different DCs and two different
    // budgets. Two class entries of the same class (a messy import can
    // produce them) are likewise two books, for the same reason the
    // prepared counts are per entry. The unlisted source uses the SAME key:
    // appending it to the list-backed entries without checking that key
    // first would duplicate any spell that is both on a reachable list and
    // on the character's own row.
    private List<SpellbookEntryDTO> availableEntries(Character character, List<Class> casterEntries,
                                                     List<CharacterSpell> preparedRows,
                                                     List<CharacterSpell> allRows, int characterLevel,
                                                     TrailContext trail) {
        Map<Long, Set<Long>> byDefinition = spellIdsByGlobalClass(character, casterEntries);
        Map<Long, Set<Long>> byCampaignClass = spellIdsByHomebrewClass(character, casterEntries);

        Map<Long, Set<Long>> spellIdsByEntry = new LinkedHashMap<>();
        for (Class entry : casterEntries) {
            Set<Long> spellIds = new LinkedHashSet<>();
            if (entry.getClassDefinition() != null) {
                spellIds.addAll(byDefinition.getOrDefault(entry.getClassDefinition().getId(), Set.of()));
            }
            if (entry.getCampaignClass() != null) {
                spellIds.addAll(byCampaignClass.getOrDefault(entry.getCampaignClass().getId(), Set.of()));
            }
            if (!spellIds.isEmpty()) {
                spellIdsByEntry.put(entry.getId(), spellIds);
            }
        }

        // Every spell reachable through ANY of the character's classes --
        // used below to decide whether a class-less row is truly unlisted,
        // the same way preparedWithNoClass (below) decides whether to flag
        // it against every class that can reach it instead.
        Set<Long> reachableThroughAnyClass = spellIdsByEntry.values().stream()
                .flatMap(Set::stream)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        // The second source: ANY of the character's rows (prepared or not)
        // whose (class, spell) key is not among the reachable lists above.
        // A row with no class link is checked against EVERY class's
        // reachable spells, not against a "null" key -- it is not unlisted
        // merely for lacking a class, only when no class of this
        // character's can reach it either, the same rule preparedWithNoClass
        // applies for flagging it prepared. Read from allRows -- fetched
        // once, in the same fetch-joined query preparedRows is filtered
        // from -- rather than a second repository call, so this second
        // source costs no extra statement.
        List<CharacterSpell> unlistedRows = allRows.stream()
                .filter(row -> {
                    Class rowClass = row.getCharacterClass();
                    Set<Long> reachable = rowClass == null
                            ? reachableThroughAnyClass
                            : spellIdsByEntry.getOrDefault(rowClass.getId(), Set.of());
                    return !reachable.contains(row.getSpell().getId());
                })
                .toList();

        if (spellIdsByEntry.isEmpty() && unlistedRows.isEmpty()) {
            return List.of();
        }

        // One entity query for every spell on every one of those lists, so
        // that damages and upcast rows arrive on their SUBSELECT fetch. The
        // unlisted rows need no such query: their Spell is already the
        // managed entity findByCharacterIdWithSpells loaded above -- its
        // damages/upcastRows arrive on whichever SUBSELECT fires first
        // (preparedEntries' or this one's), because SUBSELECT fetch
        // initialises every uninitialised Spell from that ONE query
        // together, not just the entity that triggered it.
        Map<Long, Spell> spellsById = reachableThroughAnyClass.isEmpty() ? Map.of()
                : spellRepository.findAllById(reachableThroughAnyClass).stream()
                        .collect(Collectors.toMap(Spell::getId, spell -> spell, (first, second) -> first,
                                LinkedHashMap::new));

        Set<PreparedKey> prepared = preparedRows.stream()
                .filter(row -> row.getCharacterClass() != null)
                .map(row -> new PreparedKey(row.getCharacterClass().getId(), row.getSpell().getId()))
                .collect(Collectors.toSet());
        // A prepared row with NO class link -- what V25's back-fill leaves
        // for a multiclass character -- flags its spell under EVERY class
        // that can reach it, because there is nothing left to say which one
        // it belongs to. Showing it unchecked would be worse than showing
        // it under one class too many: the widened unique constraint on
        // (character, spell, class) lets the player "prepare" it a second
        // time, and they would then be spending two rows of their own
        // budget on one spell without being told.
        Set<Long> preparedWithNoClass = preparedRows.stream()
                .filter(row -> row.getCharacterClass() == null)
                .map(row -> row.getSpell().getId())
                .collect(Collectors.toSet());

        // The character's own row behind each list-backed entry, prepared or
        // not, so the entry can carry that row's trail. This matters most
        // for an UNPREPARED row: a spell the DM unprepared leaves `prepared`
        // entirely, and this list-backed entry is the only place on the
        // sheet that can still say who did it. Keyed the same way as
        // `prepared` above; a row with no class link stands in for every
        // class that can reach its spell, for the same reason
        // preparedWithNoClass does. Built once, from rows already in memory.
        Map<PreparedKey, CharacterSpell> rowsByKey = new LinkedHashMap<>();
        Map<Long, CharacterSpell> classlessRowsBySpell = new LinkedHashMap<>();
        for (CharacterSpell row : allRows) {
            if (row.getCharacterClass() != null) {
                rowsByKey.merge(new PreparedKey(row.getCharacterClass().getId(), row.getSpell().getId()),
                        row, SpellbookAssembler::moreRecentlyChanged);
            } else {
                classlessRowsBySpell.merge(row.getSpell().getId(), row, SpellbookAssembler::moreRecentlyChanged);
            }
        }

        List<SpellbookEntryDTO> entries = new ArrayList<>();
        for (Class entry : casterEntries) {
            for (Long spellId : spellIdsByEntry.getOrDefault(entry.getId(), Set.of())) {
                Spell spell = spellsById.get(spellId);
                if (spell == null) {
                    continue;
                }
                CharacterSpell row = rowsByKey.get(new PreparedKey(entry.getId(), spellId));
                if (row == null) {
                    row = classlessRowsBySpell.get(spellId);
                }
                entries.add(withTrail(entry(spell, entry,
                        prepared.contains(new PreparedKey(entry.getId(), spellId))
                                || preparedWithNoClass.contains(spellId),
                        characterLevel, false), row, trail));
            }
        }
        for (CharacterSpell row : unlistedRows) {
            // Unlike the list-backed loop above, this source is not always
            // prepared: an unprepared, unlisted row is exactly the case
            // this bucket exists for, so its own flag is read here rather
            // than assumed true.
            entries.add(withTrail(entry(row.getSpell(), row.getCharacterClass(), row.isPrepared(), characterLevel,
                    true), row, trail));
        }
        entries.sort(ENTRY_ORDER);
        return entries;
    }

    private Map<Long, Set<Long>> spellIdsByGlobalClass(Character character, List<Class> casterEntries) {
        Set<Long> definitionIds = casterEntries.stream()
                .map(Class::getClassDefinition)
                .filter(Objects::nonNull)
                .map(ClassDefinition::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (definitionIds.isEmpty()) {
            return Map.of();
        }
        return group(spellListRepository.findSpellIdsByGlobalClassIds(character.getCampaignId(), definitionIds));
    }

    private Map<Long, Set<Long>> spellIdsByHomebrewClass(Character character, List<Class> casterEntries) {
        Set<Long> campaignClassIds = casterEntries.stream()
                .map(Class::getCampaignClass)
                .filter(Objects::nonNull)
                .map(CharacterClass::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (campaignClassIds.isEmpty()) {
            return Map.of();
        }
        return group(spellListRepository.findSpellIdsByHomebrewClassIds(character.getCampaignId(), campaignClassIds));
    }

    private static Map<Long, Set<Long>> group(Collection<ClassSpellRow> rows) {
        Map<Long, Set<Long>> byClass = new LinkedHashMap<>();
        for (ClassSpellRow row : rows) {
            byClass.computeIfAbsent(row.classId(), key -> new LinkedHashSet<>()).add(row.spellId());
        }
        return byClass;
    }

    // --- entries ---------------------------------------------------------

    private SpellbookEntryDTO entry(Spell spell, Class classEntry, boolean prepared, int characterLevel,
                                    boolean unlisted) {
        SpellbookEntryDTO entry = new SpellbookEntryDTO();
        entry.setSpell(SpellManagementService.toDto(spell));
        entry.setClassId(classEntry == null ? null : classEntry.getId());
        entry.setClassName(classEntry == null ? null : nameOf(classEntry));
        entry.setPrepared(prepared);
        entry.setUnlisted(unlisted);
        // A cantrip's rows are keyed by CHARACTER level, a levelled spell's
        // by slot level -- SpellUpcastResolver takes whichever the caller
        // means, and this is where that choice is made. A levelled spell
        // sits at its own level here: casting it higher is the sheet's
        // per-cast question, not the spellbook's.
        boolean cantrip = spell.getLevel() == 0;
        int castLevel = cantrip ? characterLevel : spell.getLevel();
        entry.setCastLevel(castLevel);
        // Cantrips only. At its own level a levelled spell has no
        // applicable upcast row, so `resolved` would merely restate
        // spell.damages -- a second copy of the same numbers, repeated once
        // per class the spell is reachable through. A cantrip is the case a
        // client genuinely cannot compute even with upcastRows on the wire:
        // its rows are keyed by CHARACTER level, which only the spellbook
        // knows here -- a client holding just the raw row table would have
        // to be told the character's level separately to resolve it itself.
        entry.setResolved(cantrip ? spellUpcastResolver.resolveAt(spell, castLevel) : null);
        return entry;
    }

    // --- trail -----------------------------------------------------------

    // Marks the entry when its row was last changed by someone other than
    // the character's owner, and names that someone when it is the DM. A
    // null editor (never changed since the trail existed) and the owner's
    // own edits both leave the entry unmarked. In memory only: `trail.dm`
    // was loaded with the campaign, so this costs no statement per entry --
    // SpellbookQueryCountTest seeds DM-edited rows in proportion to its
    // fixture size precisely so that a per-entry lookup here fails it.
    private static SpellbookEntryDTO withTrail(SpellbookEntryDTO entry, CharacterSpell row, TrailContext trail) {
        if (row == null || row.getLastModifiedBy() == null
                || row.getLastModifiedBy().equals(trail.characterOwnerId())) {
            return entry;
        }
        entry.setChangedByNonOwner(true);
        entry.setChangedAt(row.getLastModifiedAt());
        User dm = trail.dm();
        if (dm != null && row.getLastModifiedBy().equals(dm.getId())) {
            entry.setChangedByName(dm.getName());
        }
        return entry;
    }

    // Two rows under one key (possible only for class-less rows, which the
    // unique constraint cannot tell apart): the more recently changed one's
    // trail is the one worth showing. A never-changed row loses to any
    // changed one.
    private static CharacterSpell moreRecentlyChanged(CharacterSpell first, CharacterSpell second) {
        if (second.getLastModifiedAt() == null) {
            return first;
        }
        if (first.getLastModifiedAt() == null) {
            return second;
        }
        return second.getLastModifiedAt().isAfter(first.getLastModifiedAt()) ? second : first;
    }

    // Cantrip dice scale with the character's TOTAL level, not with the
    // level of the class the cantrip was learned through -- a Cleric 3 /
    // Wizard 2 rolls a 5th-level character's cantrips. An entry whose level
    // the import could not read contributes nothing, the same rule
    // SpellSlotCalculator applies.
    private static int characterLevel(List<Class> classEntries) {
        return classEntries.stream()
                .map(Class::getLevel)
                .filter(Objects::nonNull)
                .filter(level -> level > 0)
                .mapToInt(Integer::intValue)
                .sum();
    }

    private static SpellClass spellClassOf(Class entry) {
        return entry.getSpellcasting().isEmpty() ? null : entry.getSpellcasting().get(0);
    }

    // The entry's own imported name first: it is what the player sees on
    // the sheet, and what CharacterSpellService already reports as a
    // prepared spell's className. The linked classes are the fallback for
    // an entry the importer left unnamed.
    private static String nameOf(Class entry) {
        if (entry.getName() != null && !entry.getName().isBlank()) {
            return entry.getName();
        }
        if (entry.getClassDefinition() != null) {
            return entry.getClassDefinition().getName();
        }
        return entry.getCampaignClass() == null ? null : entry.getCampaignClass().getName();
    }
}
