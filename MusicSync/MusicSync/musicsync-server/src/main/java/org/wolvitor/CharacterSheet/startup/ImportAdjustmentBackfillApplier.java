package org.wolvitor.CharacterSheet.startup;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.CharacterSheet.derived.ImportedValues;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.CharacterSheet.services.ImportAdjustmentService;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.startup.SrdClassFeatureSeedApplier;
import org.wolvitor.Classes.startup.SrdFeatSeedApplier;
import org.wolvitor.Classes.startup.SrdSpeciesSeedApplier;
import org.wolvitor.Classes.startup.SrdSubclassSeedApplier;
import org.wolvitor.common.entitites.SeedState;
import org.wolvitor.common.repos.SeedStateRepository;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;

// One-time (seed_state-gated) D4 backfill, in three versions.
// Version 1: every character that existed when it ran got "Imported
// adjustment" rows so its sheet kept showing its pre-epic stored numbers.
// Version 2 (character creation B2a D12): imported characters get the rows
// for their six ability scores, whose stored values are the PDF's final
// numbers; nothing else is recomputed, so rows a player deleted stay deleted
// and picks that do not change a score (proficiencies, options) keep their
// effect. An ability pick would be offset like any other increase, but none
// exists on the first run: ability picks arrive with the release that runs
// this. A row the player put on a score slot keeps its effect: the sheet
// goes on showing the stored score plus that row. On a database that never
// ran version 1 the full computation runs instead, scores included (P8).
// Version 3 (character creation B2b F15): an imported character whose feats
// now make a saving throw proficient (Resilient) gets that one save's
// adjustment re-targeted, so the save keeps its PDF value; nothing else is
// recomputed. Each boot applies the missing steps in sequence (P9): from 0
// the full computation covers everything, from 1 the score rows, then the
// save re-target, and the stored version becomes 3.
// Native characters (not imported) are derived from the start and never
// touched, and so is every character created after this ran.
//
// Gated on the catalogue: the SRD seeders (orders 0-7) log and swallow
// their failures, so running after them proves nothing. The deltas are
// computed against the seeded features, and the seed_state row makes them
// permanent -- so until every content seed is applied at (at least) its
// file's version and a global class exists, this skips with a WARN and
// leaves seed_state alone, to retry on the next boot.
@Component
@RequiredArgsConstructor
@Slf4j
public class ImportAdjustmentBackfillApplier {

    static final String SEED_NAME = "import-adjustments";
    static final int VERSION = 3;

    // seed_state name -> the seed file whose `version` it must have reached.
    private static final Map<String, String> REQUIRED_SEEDS = Map.of(
            SrdClassFeatureSeedApplier.SEED_NAME, SrdClassFeatureSeedApplier.DEFAULT_RESOURCE_PATH,
            SrdSubclassSeedApplier.SEED_NAME, SrdSubclassSeedApplier.DEFAULT_RESOURCE_PATH,
            SrdSpeciesSeedApplier.SEED_NAME, SrdSpeciesSeedApplier.DEFAULT_RESOURCE_PATH,
            SrdFeatSeedApplier.SEED_NAME, SrdFeatSeedApplier.DEFAULT_RESOURCE_PATH);

    private final SeedStateRepository seedStateRepository;
    private final CharacterRepository characterRepository;
    private final ImportAdjustmentService importAdjustmentService;
    private final CharacterClassRepository classRepository;

    @Transactional
    public void apply() {
        int applied = seedStateRepository.findById(SEED_NAME).map(SeedState::getVersion).orElse(0);
        if (applied >= VERSION) {
            return;
        }
        if (!catalogueReady()) {
            return;
        }
        List<Character> characters = characterRepository.findAll().stream().filter(Character::isImported).toList();
        for (Character character : characters) {
            if (applied < 1) {
                // P8: a database that never ran version 1 gets the full computation, scores and feat saves included.
                importAdjustmentService.apply(character, ImportedValues.fromStoredColumns(character));
            } else {
                // P9: the missing steps run in sequence.
                if (applied < 2) {
                    importAdjustmentService.addScoreAdjustments(character);
                }
                importAdjustmentService.retargetFeatSaves(character);
            }
        }
        characterRepository.saveAll(characters);
        seedStateRepository.save(new SeedState(SEED_NAME, VERSION));
        log.info("Import adjustments (version {} -> {}) applied to {} imported characters.",
                applied, VERSION, characters.size());
    }

    private boolean catalogueReady() {
        for (Map.Entry<String, String> seed : REQUIRED_SEEDS.entrySet()) {
            int required = seedFileVersion(seed.getValue());
            int seeded = seedStateRepository.findById(seed.getKey()).map(SeedState::getVersion).orElse(0);
            if (required <= 0 || seeded < required) {
                log.warn("Import-adjustment backfill skipped: seed '{}' is at version {}, its file at {}; "
                        + "will retry next boot.", seed.getKey(), seeded, required);
                return false;
            }
        }
        if (!classRepository.existsByCampaignIdIsNull()) {
            log.warn("Import-adjustment backfill skipped: no global class exists yet; will retry next boot.");
            return false;
        }
        return true;
    }

    // The `version` of a seed file on the classpath, read the way the seed
    // appliers read it; 0 when the file is missing or unreadable.
    static int seedFileVersion(String resourcePath) {
        try (InputStream in = new ClassPathResource(resourcePath).getInputStream()) {
            return new ObjectMapper().readTree(in).path("version").asInt(0);
        } catch (IOException e) {
            log.warn("Could not read seed file {}: {}", resourcePath, e.getMessage());
            return 0;
        }
    }
}
