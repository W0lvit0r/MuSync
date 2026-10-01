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

// One-time (seed_state-gated) D4 backfill: every character that exists when
// this first runs gets "Imported adjustment" rows so its sheet keeps showing
// its pre-epic stored numbers. Characters created afterwards are derived
// from the start and never touched.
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
    static final int VERSION = 1;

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
        List<Character> characters = characterRepository.findAll();
        for (Character character : characters) {
            importAdjustmentService.apply(character, ImportedValues.fromStoredColumns(character));
        }
        characterRepository.saveAll(characters);
        seedStateRepository.save(new SeedState(SEED_NAME, VERSION));
        log.info("Import adjustments applied to {} characters.", characters.size());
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
