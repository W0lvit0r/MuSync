package org.wolvitor.CharacterSheet.startup;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.wolvitor.CharacterSheet.entities.ClassDefinition;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;
import org.wolvitor.CharacterSheet.repos.ClassDefinitionRepository;
import org.wolvitor.CharacterSheet.repos.ClassSpellBudgetRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// Seeds class_spell_budgets (V24) from the PHB/TCoE class tables: one row
// per (classDefinition, classLevel) for levels 1..20, for every class that
// has a Spellcasting or Pact Magic feature. Barbarian, Fighter, Monk and
// Rogue get no rows at all -- SpellBudgetCalculator (and the view) read
// that absence as "unknown", never as a budget of zero. See ClassSpellBudget
// for why a real zero (Paladin/Ranger cantrips) is seeded explicitly
// instead.
//
// @Order(1): runs after ClassDefinitionSeeder's @Order(0), since every row
// here is looked up by class name against class_definitions. See that
// class's onStartup() for why the ordering is pinned explicitly rather
// than left to undocumented @EventListener dispatch order.
//
// Idempotent like ClassDefinitionSeeder: skips entirely once this table
// holds any row. Unlike V23's caster_progression backfill, class_spell_budgets
// is brand new in V24 -- there are no pre-existing rows this guard could
// strand -- so a plain early-return is correct here and not the backfill
// trap Task 1 found.
@Component
@RequiredArgsConstructor
@Slf4j
public class ClassSpellBudgetSeeder {

    private final ClassSpellBudgetRepository classSpellBudgetRepository;
    private final ClassDefinitionRepository classDefinitionRepository;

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

    private record ClassBudgetTable(String className, int[] cantripsKnown, int[] spellsKnown) {
    }

    private static final List<ClassBudgetTable> TABLES = List.of(
            new ClassBudgetTable("Bard", BARD_CANTRIPS, BARD_KNOWN),
            new ClassBudgetTable("Cleric", CLERIC_CANTRIPS, null),
            new ClassBudgetTable("Druid", DRUID_CANTRIPS, null),
            new ClassBudgetTable("Wizard", WIZARD_CANTRIPS, null),
            new ClassBudgetTable("Artificer", ARTIFICER_CANTRIPS, null),
            new ClassBudgetTable("Sorcerer", SORCERER_CANTRIPS, SORCERER_KNOWN),
            new ClassBudgetTable("Warlock", WARLOCK_CANTRIPS, WARLOCK_KNOWN),
            new ClassBudgetTable("Paladin", NO_CANTRIPS, null),
            new ClassBudgetTable("Ranger", NO_CANTRIPS, RANGER_KNOWN)
    );

    @Order(1)
    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        if (classSpellBudgetRepository.count() > 0) {
            return;
        }

        List<ClassSpellBudget> rows = new ArrayList<>();
        for (ClassBudgetTable table : TABLES) {
            Optional<ClassDefinition> definition = classDefinitionRepository.findByNameIgnoreCase(table.className());
            if (definition.isEmpty()) {
                log.warn("Class-Spell-Budget seed skipped {}: no matching class_definitions row.", table.className());
                continue;
            }
            for (int level = 1; level <= MAX_LEVEL; level++) {
                Integer spellsKnown = table.spellsKnown() == null ? null : table.spellsKnown()[level - 1];
                rows.add(new ClassSpellBudget(
                        null, definition.get(), level, table.cantripsKnown()[level - 1], spellsKnown));
            }
        }
        classSpellBudgetRepository.saveAll(rows);
        log.info("Class-Spell-Budget seed inserted: {} rows.", rows.size());
    }
}
