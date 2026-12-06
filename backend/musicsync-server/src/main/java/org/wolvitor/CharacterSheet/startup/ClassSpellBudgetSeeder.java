package org.wolvitor.CharacterSheet.startup;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;
import org.wolvitor.CharacterSheet.repos.ClassSpellBudgetRepository;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.repos.CharacterClassRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

// Seeds class_spell_budgets from the PHB/TCoE class tables: one row per
// (global class, classLevel) for levels 1..20, for every class that has a
// Spellcasting or Pact Magic feature. Barbarian, Fighter, Monk and Rogue
// get no rows at all -- SpellBudgetCalculator (and the view) read that
// absence as "unknown", never as a budget of zero. See ClassSpellBudget for
// why a real zero (Paladin/Ranger cantrips) is seeded explicitly instead.
//
// An upsert keyed on the global class's source key (class-model-merge D9),
// run on every boot, so a fix to these tables reaches every environment.
// Only global classes are touched; a homebrew class's budget rows belong to
// its DM.
//
// @Order(1): runs after GlobalClassSeeder's @Order(0), since every row here
// is looked up by source key against the global classes it seeds. On a
// from-empty database within a single boot, @EventListener dispatch order
// across beans is otherwise undocumented.
@Component
@RequiredArgsConstructor
@Slf4j
public class ClassSpellBudgetSeeder {

    private final ClassSpellBudgetRepository classSpellBudgetRepository;
    private final CharacterClassRepository characterClassRepository;

    private static final int MAX_LEVEL = 20;

    // cantripsKnown by class level 1..20. Verified against the PHB (and
    // TCoE for Artificer) before seeding -- see the task report for the
    // full table-by-table check.
    private static final int[] BARD_CANTRIPS =      {2, 2, 2, 3, 3, 3, 3, 3, 3, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4};
    private static final int[] CLERIC_CANTRIPS =    {3, 3, 3, 4, 4, 4, 4, 4, 4, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5};
    private static final int[] DRUID_CANTRIPS =     {2, 2, 2, 3, 3, 3, 3, 3, 3, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4};
    private static final int[] SORCERER_CANTRIPS =  {4, 4, 4, 5, 5, 5, 5, 5, 5, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6};
    private static final int[] WARLOCK_CANTRIPS =   {2, 2, 2, 3, 3, 3, 3, 3, 3, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4};
    private static final int[] WIZARD_CANTRIPS =    {3, 3, 3, 4, 4, 4, 4, 4, 4, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5};
    private static final int[] ARTIFICER_CANTRIPS = {2, 2, 2, 2, 2, 2, 2, 2, 2, 3, 3, 3, 3, 4, 4, 4, 4, 4, 4, 4};
    private static final int[] NO_CANTRIPS =        {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0};

    // spellsKnown by class level 1..20 -- known casters only. Prepared
    // casters (Cleric, Druid, Wizard, Paladin, Artificer) seed null here
    // and compute their count instead (SpellBudgetCalculator).
    private static final int[] BARD_KNOWN =     {4, 5, 6, 7, 8, 9, 10, 11, 12, 14, 15, 15, 16, 18, 19, 19, 20, 22, 22, 22};
    private static final int[] SORCERER_KNOWN = {2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 12, 13, 13, 14, 14, 15, 15, 15, 15};
    private static final int[] WARLOCK_KNOWN =  {2, 3, 4, 5, 6, 7, 8, 9, 10, 10, 11, 11, 12, 12, 13, 13, 14, 14, 15, 15};
    private static final int[] RANGER_KNOWN =   {0, 2, 3, 3, 4, 4, 5, 5, 6, 6, 7, 7, 8, 8, 9, 9, 10, 10, 11, 11};

    private record ClassBudgetTable(String sourceKey, int[] cantripsKnown, int[] spellsKnown) {
    }

    private static final List<ClassBudgetTable> TABLES = List.of(
            new ClassBudgetTable("bard", BARD_CANTRIPS, BARD_KNOWN),
            new ClassBudgetTable("cleric", CLERIC_CANTRIPS, null),
            new ClassBudgetTable("druid", DRUID_CANTRIPS, null),
            new ClassBudgetTable("wizard", WIZARD_CANTRIPS, null),
            new ClassBudgetTable("artificer", ARTIFICER_CANTRIPS, null),
            new ClassBudgetTable("sorcerer", SORCERER_CANTRIPS, SORCERER_KNOWN),
            new ClassBudgetTable("warlock", WARLOCK_CANTRIPS, WARLOCK_KNOWN),
            new ClassBudgetTable("paladin", NO_CANTRIPS, null),
            new ClassBudgetTable("ranger", NO_CANTRIPS, RANGER_KNOWN)
    );

    @Order(1)
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void onStartup() {
        List<ClassSpellBudget> rows = new ArrayList<>();
        for (ClassBudgetTable table : TABLES) {
            Optional<CharacterClass> global = characterClassRepository.findBySourceKey(table.sourceKey());
            if (global.isEmpty()) {
                log.warn("Class-Spell-Budget seed skipped {}: no global class with that source key.", table.sourceKey());
                continue;
            }
            Map<Integer, ClassSpellBudget> existing = classSpellBudgetRepository
                    .findByCharacterClass_IdAndSubclassIsNull(global.get().getId())
                    .stream().collect(Collectors.toMap(ClassSpellBudget::getClassLevel, Function.identity()));
            for (int level = 1; level <= MAX_LEVEL; level++) {
                ClassSpellBudget row = existing.getOrDefault(level, new ClassSpellBudget(null, global.get(), level, null, null));
                row.setCantripsKnown(table.cantripsKnown()[level - 1]);
                row.setSpellsKnown(table.spellsKnown() == null ? null : table.spellsKnown()[level - 1]);
                rows.add(row);
            }
        }
        classSpellBudgetRepository.saveAll(rows);
    }
}
