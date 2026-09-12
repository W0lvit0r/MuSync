package org.wolvitor.CharacterSheet.startup;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.wolvitor.CharacterSheet.entities.ClassDefinition;
import org.wolvitor.CharacterSheet.repos.ClassDefinitionRepository;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.Die;

import java.util.List;

// Real application data every environment needs to import a character at
// all -- runs unconditionally at boot, same as ConsentTopicSeeder.
// Idempotent: only inserts when the table is empty.
@Component
@RequiredArgsConstructor
@Slf4j
public class ClassDefinitionSeeder {

    private final ClassDefinitionRepository classDefinitionRepository;

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        if (classDefinitionRepository.count() > 0) {
            return;
        }

        List<ClassDefinition> defaults = List.of(
                new ClassDefinition(null, "Artificer", List.of(Ability.INT), Die.D8),
                new ClassDefinition(null, "Barbarian", List.of(Ability.STR), Die.D12),
                new ClassDefinition(null, "Bard", List.of(Ability.CHA), Die.D8),
                new ClassDefinition(null, "Cleric", List.of(Ability.WIS), Die.D8),
                new ClassDefinition(null, "Druid", List.of(Ability.WIS), Die.D8),
                new ClassDefinition(null, "Fighter", List.of(Ability.STR, Ability.DEX), Die.D10),
                new ClassDefinition(null, "Monk", List.of(Ability.DEX, Ability.WIS), Die.D8),
                new ClassDefinition(null, "Paladin", List.of(Ability.STR, Ability.CHA), Die.D10),
                new ClassDefinition(null, "Ranger", List.of(Ability.DEX, Ability.WIS), Die.D10),
                new ClassDefinition(null, "Rogue", List.of(Ability.DEX), Die.D8),
                new ClassDefinition(null, "Sorcerer", List.of(Ability.CHA), Die.D6),
                new ClassDefinition(null, "Warlock", List.of(Ability.CHA), Die.D8),
                new ClassDefinition(null, "Wizard", List.of(Ability.INT), Die.D6)
        );
        classDefinitionRepository.saveAll(defaults);
        log.info("Class-Definition seed inserted: {} classes.", defaults.size());
    }
}
