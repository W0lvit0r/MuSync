package org.wolvitor.CharacterSheet.startup;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.CharacterSheet.derived.ImportedValues;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.CharacterSheet.services.ImportAdjustmentService;
import org.wolvitor.common.entitites.SeedState;
import org.wolvitor.common.repos.SeedStateRepository;

import java.util.List;

// One-time (seed_state-gated) D4 backfill: every character that exists when
// this first runs gets "Imported adjustment" rows so its sheet keeps showing
// its pre-epic stored numbers. Characters created afterwards are derived
// from the start and never touched.
@Component
@RequiredArgsConstructor
@Slf4j
public class ImportAdjustmentBackfillApplier {

    static final String SEED_NAME = "import-adjustments";
    static final int VERSION = 1;

    private final SeedStateRepository seedStateRepository;
    private final CharacterRepository characterRepository;
    private final ImportAdjustmentService importAdjustmentService;

    @Transactional
    public void apply() {
        int applied = seedStateRepository.findById(SEED_NAME).map(SeedState::getVersion).orElse(0);
        if (applied >= VERSION) {
            return;
        }
        List<Character> characters = characterRepository.findAll();
        for (Character character : characters) {
            importAdjustmentService.apply(character, ImportedValues.fromStoredColumns(character));
        }
        characterRepository.saveAll(characters);
        seedStateRepository.save(new SeedState(SEED_NAME, VERSION));
        log.info("Import adjustments applied to {} characters.", characters.size());
    }
}
