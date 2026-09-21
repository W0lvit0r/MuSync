package org.wolvitor.Classes.startup;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.utils.ClassNames;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.enums.Die;

import java.util.ArrayList;
import java.util.List;

// Upserts the 13 SRD classes as global classes (campaignId null) on every
// boot, keyed on source_key, so a fix to this table reaches every
// environment (class-model-merge D9). Runs unconditionally, like the
// seeder it replaces (ClassDefinitionSeeder).
@Component
@RequiredArgsConstructor
@Slf4j
public class GlobalClassSeeder {

    record GlobalClassSeed(String sourceKey, String name, List<Ability> mainAbilities, Die hitDie,
                           CasterProgression casterProgression) {
    }

    static final List<GlobalClassSeed> SEEDS = List.of(
            new GlobalClassSeed("artificer", "Artificer", List.of(Ability.INT), Die.D8, CasterProgression.HALF_UP),
            new GlobalClassSeed("barbarian", "Barbarian", List.of(Ability.STR), Die.D12, CasterProgression.NONE),
            new GlobalClassSeed("bard", "Bard", List.of(Ability.CHA), Die.D8, CasterProgression.FULL),
            new GlobalClassSeed("cleric", "Cleric", List.of(Ability.WIS), Die.D8, CasterProgression.FULL),
            new GlobalClassSeed("druid", "Druid", List.of(Ability.WIS), Die.D8, CasterProgression.FULL),
            new GlobalClassSeed("fighter", "Fighter", List.of(Ability.STR, Ability.DEX), Die.D10, CasterProgression.NONE),
            new GlobalClassSeed("monk", "Monk", List.of(Ability.DEX, Ability.WIS), Die.D8, CasterProgression.NONE),
            new GlobalClassSeed("paladin", "Paladin", List.of(Ability.STR, Ability.CHA), Die.D10, CasterProgression.HALF),
            new GlobalClassSeed("ranger", "Ranger", List.of(Ability.DEX, Ability.WIS), Die.D10, CasterProgression.HALF),
            new GlobalClassSeed("rogue", "Rogue", List.of(Ability.DEX), Die.D8, CasterProgression.NONE),
            new GlobalClassSeed("sorcerer", "Sorcerer", List.of(Ability.CHA), Die.D6, CasterProgression.FULL),
            new GlobalClassSeed("warlock", "Warlock", List.of(Ability.CHA), Die.D8, CasterProgression.PACT),
            new GlobalClassSeed("wizard", "Wizard", List.of(Ability.INT), Die.D6, CasterProgression.FULL)
    );

    private final CharacterClassRepository repository;

    @Order(0)
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void onStartup() {
        SEEDS.forEach(this::upsert);
    }

    private void upsert(GlobalClassSeed seed) {
        CharacterClass global = repository.findBySourceKey(seed.sourceKey())
                .or(() -> repository.findGlobalByNormalizedName(ClassNames.normalize(seed.name())))
                .orElse(null);
        boolean created = global == null;
        if (created) {
            global = new CharacterClass(null, null, seed.name(), new ArrayList<>());
        }
        global.setSourceKey(seed.sourceKey());
        global.setName(seed.name());
        global.setHitDie(seed.hitDie());
        global.setCasterProgression(seed.casterProgression());
        global.getMainAbilities().clear();
        global.getMainAbilities().addAll(seed.mainAbilities());
        CharacterClass saved = repository.save(global);
        if (created) {
            log.info("Global class seeded: {}", saved.getName());
            renameCollidingHomebrew(saved);
        }
    }

    // D9: a new global may collide with an existing homebrew name. Apply
    // the same rule as V28: rename to "(Homebrew)" and make it the
    // campaign's replacement for the new global if none exists yet.
    private void renameCollidingHomebrew(CharacterClass global) {
        for (CharacterClass homebrew : repository.findHomebrewByNormalizedName(ClassNames.normalize(global.getName()))) {
            Long campaignId = homebrew.getCampaignId();
            String newName = ClassNames.homebrewName(homebrew.getName(), n ->
                    repository.findInCampaignByNormalizedName(campaignId, n).isPresent()
                            || repository.findGlobalByNormalizedName(n).isPresent());
            log.warn("Renamed homebrew class {} in campaign {} from '{}' to '{}': it collided with a new global class.",
                    homebrew.getId(), campaignId, homebrew.getName(), newName);
            homebrew.setName(newName);
            if (repository.findByCampaignIdAndReplacesClass_Id(campaignId, global.getId()).isEmpty()) {
                homebrew.setReplacesClass(global);
            }
            repository.save(homebrew);
        }
    }
}
