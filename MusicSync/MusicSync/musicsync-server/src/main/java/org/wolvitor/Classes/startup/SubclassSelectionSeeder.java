package org.wolvitor.Classes.startup;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.enums.FeatureKind;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// Subclasses spec D14: one SUBCLASS_SELECTION per global class, with the
// PHB feature name -- the PDF import finds the chosen subclass by this name
// (D16). Runs after GlobalClassSeeder (0) and ClassSpellBudgetSeeder (1).
@Component
@RequiredArgsConstructor
@Slf4j
public class SubclassSelectionSeeder {

    record SelectionSeed(String sourceKey, String featureName, int level) {
    }

    static final List<SelectionSeed> SEEDS = List.of(
            new SelectionSeed("cleric", "Divine Domain", 1),
            new SelectionSeed("sorcerer", "Sorcerous Origin", 1),
            new SelectionSeed("warlock", "Otherworldly Patron", 1),
            new SelectionSeed("druid", "Druid Circle", 2),
            new SelectionSeed("wizard", "Arcane Tradition", 2),
            new SelectionSeed("barbarian", "Primal Path", 3),
            new SelectionSeed("bard", "Bard College", 3),
            new SelectionSeed("fighter", "Martial Archetype", 3),
            new SelectionSeed("monk", "Monastic Tradition", 3),
            new SelectionSeed("paladin", "Sacred Oath", 3),
            new SelectionSeed("ranger", "Ranger Archetype", 3),
            new SelectionSeed("rogue", "Roguish Archetype", 3),
            new SelectionSeed("artificer", "Artificer Specialist", 3)
    );

    private final CharacterClassRepository repository;

    @Order(2)
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void onStartup() {
        SEEDS.forEach(this::upsert);
    }

    private void upsert(SelectionSeed seed) {
        Optional<CharacterClass> global = repository.findBySourceKey(seed.sourceKey());
        if (global.isEmpty()) {
            log.warn("Subclass-Selection seed skipped {}: no global class with that source key.", seed.sourceKey());
            return;
        }
        CharacterClass cls = global.get();
        Feature selection = cls.getFeatures().stream()
                .filter(f -> f.getKind() == FeatureKind.SUBCLASS_SELECTION)
                .findFirst()
                .orElseGet(() -> {
                    Feature created = new Feature(null, cls, seed.level(), "", null, null, new ArrayList<>(), new ArrayList<>());
                    created.setKind(FeatureKind.SUBCLASS_SELECTION);
                    cls.getFeatures().add(created);
                    return created;
                });
        selection.setName(seed.featureName());
        selection.setLevel(seed.level());
        selection.setDescription("At level " + seed.level() + " you choose your " + seed.featureName() + ".");
        repository.save(cls);
    }
}
