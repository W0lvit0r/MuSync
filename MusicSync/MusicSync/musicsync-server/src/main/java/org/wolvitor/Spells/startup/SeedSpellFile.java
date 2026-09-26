package org.wolvitor.Spells.startup;

import java.util.List;

// The whole content of musicsync-server/src/main/resources/seed/srd-spells.json.
// `version` is bumped by one on every content change to the file -- SeedState
// ("srd-spells") records the last version a startup seeder applied, so a
// deploy with an unchanged file is a no-op re-read rather than a re-upsert.
// Consumed both by SeedFileGenerator (writes it) and by SrdSpellSeeder /
// SrdSpellSeedFileTest (read it) -- the shared shape is the whole point of
// putting this in main sources rather than duplicating it per consumer.
public record SeedSpellFile(int version, String generatedAt, String source, List<SeedSpell> spells) {
}
