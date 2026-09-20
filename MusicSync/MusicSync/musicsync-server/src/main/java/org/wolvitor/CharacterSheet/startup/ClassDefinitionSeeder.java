package org.wolvitor.CharacterSheet.startup;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.wolvitor.CharacterSheet.entities.ClassDefinition;
import org.wolvitor.CharacterSheet.repos.ClassDefinitionRepository;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.enums.Die;

import java.util.List;

// Real application data every environment needs to import a character at
// all -- runs unconditionally at boot, same as ConsentTopicSeeder.
// Idempotent: only inserts when the table is empty.
//
// The caster_progression backfill for rows that predate that column lives
// in V23__caster_progression.sql, not here -- it is a one-time data fix for
// every environment that already held these 13 rows, and a Flyway migration
// runs it exactly once, tracked, instead of this seeder re-checking 13 rows
// on every boot forever.
@Component
@RequiredArgsConstructor
@Slf4j
public class ClassDefinitionSeeder {

    private final ClassDefinitionRepository classDefinitionRepository;

    // @Order pins this ahead of ClassSpellBudgetSeeder, which looks up rows
    // here by class name: on a from-empty database within a single boot,
    // @EventListener dispatch order across beans is otherwise undocumented,
    // and ClassSpellBudgetSeeder finding nothing here would seed 0 rows
    // and never retry (its own idempotence guard only checks its own
    // table). Every already-deployed environment already holds these 13
    // rows (V23's backfill comment), so this only matters for a genuinely
    // fresh boot.
    @Order(0)
    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        if (classDefinitionRepository.count() > 0) {
            return;
        }

        List<ClassDefinition> defaults = List.of(
                new ClassDefinition(null, "Artificer", List.of(Ability.INT), Die.D8, CasterProgression.HALF_UP),
                new ClassDefinition(null, "Barbarian", List.of(Ability.STR), Die.D12, CasterProgression.NONE),
                new ClassDefinition(null, "Bard", List.of(Ability.CHA), Die.D8, CasterProgression.FULL),
                new ClassDefinition(null, "Cleric", List.of(Ability.WIS), Die.D8, CasterProgression.FULL),
                new ClassDefinition(null, "Druid", List.of(Ability.WIS), Die.D8, CasterProgression.FULL),
                new ClassDefinition(null, "Fighter", List.of(Ability.STR, Ability.DEX), Die.D10, CasterProgression.NONE),
                new ClassDefinition(null, "Monk", List.of(Ability.DEX, Ability.WIS), Die.D8, CasterProgression.NONE),
                new ClassDefinition(null, "Paladin", List.of(Ability.STR, Ability.CHA), Die.D10, CasterProgression.HALF),
                new ClassDefinition(null, "Ranger", List.of(Ability.DEX, Ability.WIS), Die.D10, CasterProgression.HALF),
                new ClassDefinition(null, "Rogue", List.of(Ability.DEX), Die.D8, CasterProgression.NONE),
                new ClassDefinition(null, "Sorcerer", List.of(Ability.CHA), Die.D6, CasterProgression.FULL),
                new ClassDefinition(null, "Warlock", List.of(Ability.CHA), Die.D8, CasterProgression.PACT),
                new ClassDefinition(null, "Wizard", List.of(Ability.INT), Die.D6, CasterProgression.FULL)
        );
        classDefinitionRepository.saveAll(defaults);
        log.info("Class-Definition seed inserted: {} classes.", defaults.size());
    }
}
