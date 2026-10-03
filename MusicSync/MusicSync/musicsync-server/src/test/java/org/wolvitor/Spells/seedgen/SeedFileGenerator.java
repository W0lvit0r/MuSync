package org.wolvitor.Spells.seedgen;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.entities.SpellUpcastRow;
import org.wolvitor.Spells.importer.Open5eSpellDTO;
import org.wolvitor.Spells.importer.Open5eSpellImportService;
import org.wolvitor.Spells.startup.SeedDamage;
import org.wolvitor.Spells.startup.SeedSpell;
import org.wolvitor.Spells.startup.SeedSpellFile;
import org.wolvitor.Spells.startup.SeedUpcastRow;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

// Offline, Spring-free tool: reads the Open5e snapshot committed by Task 2
// (curation/spells/source/open5e-srd-2014-spells.json), runs it through the
// SAME parsing Open5eSpellImportService uses for a live import (via the
// public Open5eSpellImportService.parseToNewSpell composing method -- no
// parsing rule is duplicated here), and writes v1 of
// musicsync-server/src/main/resources/seed/srd-spells.json.
//
// This is test-scope code with no Spring context: it never starts the
// application (which would boot against the production datasource -- see
// the epic's Global Constraints) and it is not part of the normal test
// suite. It runs exactly once per content change to the snapshot or the
// parsing it reuses; its own "test" is Assumptions-gated so a plain
// `mvn test` always skips it.
//
// Run it with (from MusicSync/MusicSync/, the repo root):
//   mvn -q -pl musicsync-server test-compile
//   mvn -q -pl musicsync-server test -Dtest=SeedFileGenerator#generateSeedFile -DgenerateSeed=true
//
// The first command only needs re-running after an actual source change;
// the second is the one that regenerates the file. Verify with:
//   mvn -q -pl musicsync-server test -Dtest=SrdSpellSeedFileTest
class SeedFileGenerator {

    private static final String SOURCE = "open5e srd-2014";
    private static final int VERSION = 1;
    private static final String PRE_CURATION_NOTE =
            "pre-curation: parsed from the Open5e snapshot; mechanics unverified";

    // Gate, not @Disabled: a plain `mvn test` run then reports this test as
    // SKIPPED (visible in the surefire summary) rather than silently
    // excluding it via naming convention or annotation, and running it
    // deliberately is a single extra -D flag, not a special JUnit runner
    // invocation.
    @Test
    void generateSeedFile() throws IOException {
        Assumptions.assumeTrue(Boolean.getBoolean("generateSeed"),
                "Skipped by default -- pass -DgenerateSeed=true to actually (re)write the seed file.");
        main(new String[0]);
    }

    public static void main(String[] args) throws IOException {
        Path repoRoot = findRepoRoot();
        Path snapshotFile = repoRoot.resolve("curation/spells/source/open5e-srd-2014-spells.json");
        Path outputFile = repoRoot.resolve("musicsync-server/src/main/resources/seed/srd-spells.json");

        ObjectMapper mapper = new ObjectMapper();
        Open5eSpellDTO[] rawSpells = mapper.readValue(snapshotFile.toFile(), Open5eSpellDTO[].class);
        System.out.println("Read " + rawSpells.length + " raw spell records from " + snapshotFile);

        List<SeedSpell> seedSpells = new ArrayList<>();
        List<String> failures = new ArrayList<>();
        for (Open5eSpellDTO raw : rawSpells) {
            try {
                Spell parsed = Open5eSpellImportService.parseToNewSpell(raw);
                seedSpells.add(toSeedSpell(parsed, raw.getKey()));
            } catch (Exception e) {
                failures.add(raw.getKey() + " ('" + raw.getName() + "'): " + e);
            }
        }

        // Every one of the 319 snapshot records must parse and be seeded --
        // a skip here is silently invisible in the committed file (it would
        // just have fewer than 319 entries), so it is treated as fatal
        // rather than logged-and-skipped the way the live importer treats a
        // single bad record among many.
        if (!failures.isEmpty()) {
            StringBuilder message = new StringBuilder(failures.size() + " of " + rawSpells.length
                    + " snapshot records failed to parse; refusing to write a short seed file:\n");
            failures.forEach(f -> message.append("  - ").append(f).append('\n'));
            throw new IllegalStateException(message.toString());
        }

        seedSpells.sort(Comparator.comparing(s -> s.name().toLowerCase(Locale.ROOT)));

        SeedSpellFile file = new SeedSpellFile(VERSION, Instant.now().toString(), SOURCE, seedSpells);

        Files.createDirectories(outputFile.getParent());
        mapper.writerWithDefaultPrettyPrinter().writeValue(outputFile.toFile(), file);

        System.out.println("Wrote " + seedSpells.size() + " spells to " + outputFile
                + " (" + Files.size(outputFile) + " bytes)");
    }

    private static SeedSpell toSeedSpell(Spell spell, String sourceKey) {
        List<SeedDamage> damages = spell.getDamages().stream()
                .map(SeedFileGenerator::toSeedDamage)
                .toList();
        List<SeedUpcastRow> upcastRows = spell.getUpcastRows().stream()
                .map(SeedFileGenerator::toSeedUpcastRow)
                .toList();

        return new SeedSpell(
                spell.getName(),
                spell.getLevel(),
                spell.getSchool(),
                spell.getCastingTime(),
                spell.getCastingTimeAmount(),
                spell.getRangeType(),
                spell.getRangeFeet(),
                spell.getAreaOfEffectShape(),
                spell.getAreaOfEffectSize(),
                spell.getAreaOfEffectSize2(),
                spell.isVerbalComponent(),
                spell.isSomaticComponent(),
                spell.isMaterialComponent(),
                spell.getMaterialDescription(),
                spell.isConcentration(),
                spell.isRitual(),
                spell.getDuration(),
                spell.getDurationUnit(),
                spell.getDescription(),
                spell.getHigherLevelDescription(),
                spell.isAttackRoll(),
                spell.getSaveAbility(),
                spell.getTargetCount(),
                damages,
                upcastRows,
                sourceKey,
                // The v1 generator predates class lists; curation/spells/
                // build-seed.mjs fills them in.
                List.of(),
                PRE_CURATION_NOTE
        );
    }

    private static SeedDamage toSeedDamage(Damage damage) {
        return new SeedDamage(
                damage.getDie(),
                damage.getAmount(),
                damage.getBaseDamage(),
                damage.getDamageType(),
                damage.getValueSource(),
                damage.getAbilityRef(),
                damage.getCastQuantity()
        );
    }

    private static SeedUpcastRow toSeedUpcastRow(SpellUpcastRow row) {
        return new SeedUpcastRow(
                row.getLevel(),
                row.getDieAmount(),
                row.getDieType(),
                row.getFlatDamage(),
                row.getQuantityOfCasts(),
                row.getTargetCount(),
                row.getDuration(),
                row.getDurationUnit(),
                row.getAreaSize(),
                row.getConcentration()
        );
    }

    // Locates the monorepo root regardless of whether Maven forked this JVM
    // with its working directory at the repo root or at musicsync-server/
    // (both are observed depending on how the goal is invoked) -- walks up
    // from the process's working directory looking for the sibling
    // "curation" and "musicsync-server" directories that mark it.
    private static Path findRepoRoot() {
        Path dir = new File("").getAbsoluteFile().toPath();
        for (int i = 0; i < 6 && dir != null; i++) {
            if (Files.isDirectory(dir.resolve("curation")) && Files.isDirectory(dir.resolve("musicsync-server"))) {
                return dir;
            }
            dir = dir.getParent();
        }
        throw new IllegalStateException(
                "Could not locate the repo root (a directory containing both 'curation' and "
                        + "'musicsync-server') by walking up from " + new File("").getAbsolutePath());
    }
}
