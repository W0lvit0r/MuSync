package org.wolvitor.Spells.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Spells.repos.ClassSpellRow;
import org.wolvitor.Spells.repos.SpellListRepository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// B3a S2: the ONE rule for "a class's spells in a campaign" -- the seeded
// standard list (class_spells) plus the campaign's own DM spell lists
// (which only ever add), following a homebrew class to the global class it
// replaces. The spellbook, the PDF import and the member spell list all ask
// here; each answer costs a constant number of statements.
@Component
@RequiredArgsConstructor
public class ClassSpellLists {

    private final SpellListRepository spellListRepository;
    private final CharacterClassRepository characterClassRepository;

    // The class itself, plus the global class it replaces (if any): the
    // replacement stands in for the global in its campaign (class-model
    // merge D8). No statement: a lazy replacesClass proxy answers getId().
    public Set<Long> listClassIds(CharacterClass cls) {
        Set<Long> ids = new LinkedHashSet<>();
        if (cls == null || cls.getId() == null) {
            return ids;
        }
        ids.add(cls.getId());
        CharacterClass replaced = cls.getReplacesClass();
        if (replaced != null && replaced.getId() != null) {
            ids.add(replaced.getId());
        }
        return ids;
    }

    // P1: the lists a class entry draws on -- its casting subclass's spell
    // list class when it names one (Eldritch Knight -> Wizard), else the
    // linked class's. Empty for an unlinked entry. No statement beyond what
    // the entry's fetched associations already cost.
    public Set<Long> listClassIds(Class entry) {
        return listClassIds(listClass(entry));
    }

    // P1: the class whose spell list a class entry chooses from -- the one
    // its casting subclass names, else its linked class. Null for an unlinked
    // entry. The spell messages name this class ("Not on the Wizard spell
    // list." for an Eldritch Knight).
    public CharacterClass listClass(Class entry) {
        Subclass subclass = entry.getLinkedSubclass();
        if (subclass != null && subclass.getSpellListClass() != null
                && subclass.getCasterProgression() != null
                && subclass.getCasterProgression() != CasterProgression.NONE) {
            return subclass.getSpellListClass();
        }
        return entry.getLinkedClass();
    }

    public boolean onClassList(Long campaignId, Long classId, Long spellId) {
        if (classId == null || spellId == null) {
            return false;
        }
        Set<Long> classIds = characterClassRepository.findById(classId)
                .map(this::listClassIds)
                .orElseGet(() -> new LinkedHashSet<>(List.of(classId)));
        if (spellListRepository.countSeededOnClasses(classIds, spellId) > 0) {
            return true;
        }
        return campaignId != null && spellListRepository.countSpellOnClassLists(campaignId, classIds, spellId) > 0;
    }

    // Spell ids per class id, for exactly the class ids asked (callers pass
    // listClassIds already expanded): seeded and DM rows united. Two
    // statements however many classes are asked.
    public Map<Long, Set<Long>> spellIdsByClass(Long campaignId, Collection<Long> classIds) {
        if (classIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Set<Long>> byClass = new LinkedHashMap<>();
        addRows(byClass, spellListRepository.findSeededSpellIdsByClassIds(classIds));
        if (campaignId != null) {
            addRows(byClass, spellListRepository.findSpellIdsByClassIds(campaignId, classIds));
        }
        return byClass;
    }

    public Set<Long> spellIdsOf(Long campaignId, Collection<Long> classIds) {
        Set<Long> spellIds = new LinkedHashSet<>();
        spellIdsByClass(campaignId, classIds).values().forEach(spellIds::addAll);
        return spellIds;
    }

    // P2: for each spell, the classes whose list holds it in this campaign
    // -- seeded classes, the classes of the campaign's spell lists, and every
    // homebrew class of the campaign that replaces one of those.
    public Map<Long, Set<Long>> classIdsBySpell(Long campaignId) {
        Map<Long, Set<Long>> bySpell = new LinkedHashMap<>();
        for (ClassSpellRow row : spellListRepository.findAllSeededSpellIds()) {
            bySpell.computeIfAbsent(row.spellId(), key -> new LinkedHashSet<>()).add(row.classId());
        }
        if (campaignId == null) {
            return bySpell;
        }
        for (ClassSpellRow row : spellListRepository.findAllSpellIdsByCampaign(campaignId)) {
            bySpell.computeIfAbsent(row.spellId(), key -> new LinkedHashSet<>()).add(row.classId());
        }
        Map<Long, List<Long>> replacers = new LinkedHashMap<>();
        for (CharacterClass own : characterClassRepository.findByCampaignId(campaignId)) {
            if (own.getReplacesClass() != null) {
                replacers.computeIfAbsent(own.getReplacesClass().getId(), key -> new ArrayList<>())
                        .add(own.getId());
            }
        }
        if (!replacers.isEmpty()) {
            for (Set<Long> classIds : bySpell.values()) {
                List<Long> extra = classIds.stream()
                        .flatMap(id -> replacers.getOrDefault(id, List.of()).stream())
                        .toList();
                classIds.addAll(extra);
            }
        }
        return bySpell;
    }

    private static void addRows(Map<Long, Set<Long>> byClass, Collection<ClassSpellRow> rows) {
        for (ClassSpellRow row : rows) {
            byClass.computeIfAbsent(row.classId(), key -> new LinkedHashSet<>()).add(row.spellId());
        }
    }
}
