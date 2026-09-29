package org.wolvitor.CharacterSheet.startup;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CharacterSheetView;

import java.util.List;
import java.util.Set;

import static org.wolvitor.enums.CharacterSheetView.COMBAT;
import static org.wolvitor.enums.CharacterSheetView.EXPLORATION;
import static org.wolvitor.enums.CharacterSheetView.SOCIAL;

// Views grouping given directly by the epic owner (no mockup file exists
// in this repo to derive it from) -- see the design doc's seed-data table
// for the source of each row.
@Component
@RequiredArgsConstructor
@Slf4j
public class SkillDefinitionSeeder {

    private final SkillDefinitionRepository skillDefinitionRepository;

    // Ahead of every content seeder (GlobalClassSeeder is @Order(0)): the
    // species seed resolves skills by name (SrdSpeciesSeedApplier), and an
    // unordered listener would run after all the ordered ones on a fresh DB.
    @Order(-1)
    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        if (skillDefinitionRepository.count() > 0) {
            return;
        }

        List<SkillDefinition> defaults = List.of(
                new SkillDefinition(null, "Acrobatics", Ability.DEX, Set.of(COMBAT, EXPLORATION)),
                new SkillDefinition(null, "Animal Handling", Ability.WIS, Set.of(COMBAT, EXPLORATION)),
                new SkillDefinition(null, "Arcana", Ability.INT, Set.of(COMBAT, EXPLORATION)),
                new SkillDefinition(null, "Athletics", Ability.STR, Set.of(COMBAT, EXPLORATION)),
                new SkillDefinition(null, "Deception", Ability.CHA, Set.of(SOCIAL)),
                new SkillDefinition(null, "History", Ability.INT, Set.of(EXPLORATION)),
                new SkillDefinition(null, "Insight", Ability.WIS, Set.of(SOCIAL)),
                new SkillDefinition(null, "Intimidation", Ability.CHA, Set.of(COMBAT, SOCIAL)),
                new SkillDefinition(null, "Investigation", Ability.INT, Set.of(COMBAT, EXPLORATION)),
                new SkillDefinition(null, "Medicine", Ability.WIS, Set.of(COMBAT, EXPLORATION, SOCIAL)),
                new SkillDefinition(null, "Nature", Ability.INT, Set.of(EXPLORATION)),
                new SkillDefinition(null, "Perception", Ability.WIS, Set.of(COMBAT, EXPLORATION)),
                new SkillDefinition(null, "Performance", Ability.CHA, Set.of(SOCIAL)),
                new SkillDefinition(null, "Persuasion", Ability.CHA, Set.of(SOCIAL)),
                new SkillDefinition(null, "Religion", Ability.INT, Set.of(EXPLORATION)),
                new SkillDefinition(null, "Sleight of Hand", Ability.DEX, Set.of(COMBAT, EXPLORATION, SOCIAL)),
                new SkillDefinition(null, "Stealth", Ability.DEX, Set.of(COMBAT, EXPLORATION, SOCIAL)),
                new SkillDefinition(null, "Survival", Ability.WIS, Set.of(EXPLORATION))
        );
        skillDefinitionRepository.saveAll(defaults);
        log.info("Skill-Definition seed inserted: {} skills.", defaults.size());
    }
}
