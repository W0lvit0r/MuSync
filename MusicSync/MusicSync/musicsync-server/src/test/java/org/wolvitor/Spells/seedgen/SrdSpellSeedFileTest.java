package org.wolvitor.Spells.seedgen;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.wolvitor.Spells.startup.SeedSpell;
import org.wolvitor.Spells.startup.SeedSpellFile;
import org.wolvitor.Spells.startup.SeedUpcastRow;
import org.wolvitor.enums.DamageDie;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

// Validates musicsync-server/src/main/resources/seed/srd-spells.json, the
// committed v1 output of SeedFileGenerator (test sources,
// org.wolvitor.Spells.seedgen). Plain JUnit + Jackson -- no Spring context,
// mirroring the generator itself. Deserializing the whole file into
// SeedSpellFile/SeedSpell/SeedDamage/SeedUpcastRow is itself the proof that
// every enum field parses: an unrecognised enum name would throw here,
// failing the whole test, before any assertion below ever ran.
class SrdSpellSeedFileTest {

    private static final int EXPECTED_SPELL_COUNT = 319;

    private static SeedSpellFile loadSeedFile() throws IOException {
        // Same strict deserialization as SrdSpellSeedApplier's own mapper
        // (I2): a committed seed file that's missing a primitive field, or
        // carries an explicit null for one, must fail this validation test
        // loudly instead of silently deserializing a wrong-but-valid-
        // looking spell (e.g. level defaulting to 0).
        ObjectMapper mapper = new ObjectMapper()
                .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES);
        try (InputStream in = SrdSpellSeedFileTest.class.getResourceAsStream("/seed/srd-spells.json")) {
            assertThat(in)
                    .as("seed/srd-spells.json must exist on the classpath (generate it with SeedFileGenerator)")
                    .isNotNull();
            return mapper.readValue(in, SeedSpellFile.class);
        }
    }

    // Not pinned to exactly 1: this file needs zero code changes when a
    // curated v2+ file lands (version is bumped by one on every content
    // change, per SeedSpellFile's own contract) -- only that it never
    // regresses to something nonsensical like 0 or negative.
    @Test
    void versionIsAtLeastOne() throws IOException {
        SeedSpellFile file = loadSeedFile();
        assertThat(file.version()).isGreaterThanOrEqualTo(1);
    }

    @Test
    void hasExactly319Spells() throws IOException {
        SeedSpellFile file = loadSeedFile();
        assertThat(file.spells()).hasSize(EXPECTED_SPELL_COUNT);
    }

    @Test
    void namesAreUniqueCaseInsensitively() throws IOException {
        SeedSpellFile file = loadSeedFile();
        Set<String> lowerCaseNames = new HashSet<>();
        for (SeedSpell spell : file.spells()) {
            boolean added = lowerCaseNames.add(spell.name().toLowerCase(Locale.ROOT));
            assertThat(added).as("duplicate spell name (case-insensitive): '%s'", spell.name()).isTrue();
        }
        assertThat(lowerCaseNames).hasSize(EXPECTED_SPELL_COUNT);
    }

    // The design's actual, permanent rule (2026-09-21-spells-curation-design.md,
    // Part 1 field contract and Part 3 seed-validation list): curationNote is
    // required wherever a damage row's damageType is null -- a "choice" damage
    // type left deliberately uncaptured (Chromatic Orb, Dragon's Breath, ...).
    // This is the rule every future curated version must satisfy, so this test
    // needs zero code changes when curated v2+ lands.
    @Test
    void curationNoteIsPresentWhereverADamageRowsDamageTypeIsNull() throws IOException {
        SeedSpellFile file = loadSeedFile();
        for (SeedSpell spell : file.spells()) {
            boolean hasChoiceDamageType = spell.damages().stream().anyMatch(d -> d.damageType() == null);
            if (hasChoiceDamageType) {
                assertThat(spell.curationNote())
                        .as("curationNote for '%s' (has a damage row with a null/choice damageType)", spell.name())
                        .isNotNull()
                        .isNotBlank();
            }
        }
    }

    // v1 is pre-curation: EVERY spell (not just ones with a choice
    // damageType) carries the same blanket note, a stronger invariant than
    // the permanent rule above. Trivial to keep asserting -- guarded so it
    // silently stops applying (Assumptions, not a hard failure) the moment
    // a curated version replaces the blanket note; drop this method
    // entirely once no version ever satisfies it again.
    @Test
    void everySpellHasANonBlankCurationNoteAtVersionOne() throws IOException {
        SeedSpellFile file = loadSeedFile();
        Assumptions.assumeTrue(file.version() == 1, "only the pre-curation v1 file carries a blanket note");
        for (SeedSpell spell : file.spells()) {
            assertThat(spell.curationNote())
                    .as("curationNote for '%s'", spell.name())
                    .isNotNull()
                    .isNotBlank();
        }
    }

    // --- class lists (character creation B3a, seed v3) ------------------------

    // The global class keys a spell may name: the eight SRD caster classes
    // with a spell list. Artificer has none in the source (plan amendment P8).
    private static final Set<String> CASTER_CLASS_KEYS =
            Set.of("bard", "cleric", "druid", "paladin", "ranger", "sorcerer", "warlock", "wizard");

    private static SeedSpell spell(SeedSpellFile file, String name) {
        return file.spells().stream().filter(s -> s.name().equals(name)).findFirst()
                .orElseThrow(() -> new AssertionError("no spell named '" + name + "' in the seed file"));
    }

    @Test
    void fileVersionIs3() throws IOException {
        assertThat(loadSeedFile().version()).isEqualTo(3);
    }

    @Test
    void everySpellHasAClassesList() throws IOException {
        for (SeedSpell spell : loadSeedFile().spells()) {
            assertThat(spell.classes()).as("classes of '%s'", spell.name()).isNotNull();
            assertThat(spell.classes()).as("classes of '%s' are sorted and unique", spell.name())
                    .isSorted().doesNotHaveDuplicates();
        }
    }

    @Test
    void classKeysAreKnownGlobalClasses() throws IOException {
        for (SeedSpell spell : loadSeedFile().spells()) {
            assertThat(CASTER_CLASS_KEYS).as("class keys of '%s'", spell.name()).containsAll(spell.classes());
        }
    }

    @Test
    void sampleSpellsHaveTheirClasses() throws IOException {
        SeedSpellFile file = loadSeedFile();
        assertThat(spell(file, "Fire Bolt").classes()).containsExactly("sorcerer", "wizard");
        assertThat(spell(file, "Cure Wounds").classes())
                .containsExactly("bard", "cleric", "druid", "paladin", "ranger");
        assertThat(spell(file, "Eldritch Blast").classes()).containsExactly("warlock");
        assertThat(spell(file, "Fireball").classes()).containsExactly("sorcerer", "wizard");
        assertThat(spell(file, "Guidance").classes()).containsExactly("cleric", "druid");
        assertThat(spell(file, "Hunter's Mark").classes()).containsExactly("ranger");
        assertThat(spell(file, "Vicious Mockery").classes()).containsExactly("bard");
        assertThat(spell(file, "Wish").classes()).containsExactly("sorcerer", "wizard");
        // Paladin-only in the SRD.
        assertThat(spell(file, "Branding Smite").classes()).containsExactly("paladin");
        assertThat(spell(file, "Find Steed").classes()).containsExactly("paladin");
    }

    // The lists are the SRD BASE class lists: a spell a class only gets through
    // a subclass (cleric domain, warlock patron, druid circle) is not on that
    // class's list. The Open5e snapshot's own class field has all of these.
    @Test
    void subclassOnlySpellsAreNotOnTheBaseClassList() throws IOException {
        SeedSpellFile file = loadSeedFile();
        assertThat(spell(file, "Burning Hands").classes()).containsExactly("sorcerer", "wizard");
        assertThat(spell(file, "Scorching Ray").classes()).containsExactly("sorcerer", "wizard");
        assertThat(spell(file, "Barkskin").classes()).containsExactly("druid", "ranger");
        assertThat(spell(file, "Fireball").classes()).containsExactly("sorcerer", "wizard");
    }

    // One class_spells row per pair: pinned to the "Spells per class" counts of
    // curation/spells/report.md, so a change to a class list is a seen change.
    @Test
    void classListSizesAreTheReportedOnes() throws IOException {
        Map<String, Long> sizes = loadSeedFile().spells().stream()
                .flatMap(s -> s.classes().stream())
                .collect(Collectors.groupingBy(k -> k, Collectors.counting()));
        assertThat(sizes).containsOnly(
                Map.entry("bard", 112L), Map.entry("cleric", 105L),
                Map.entry("druid", 105L), Map.entry("paladin", 31L),
                Map.entry("ranger", 37L), Map.entry("sorcerer", 120L),
                Map.entry("warlock", 64L), Map.entry("wizard", 204L));
    }

    // The authored Paladin list (curation/spells/class-lists.json) has 31
    // spells, levels 1-5.
    @Test
    void paladinListIsTheAuthoredOne() throws IOException {
        List<SeedSpell> paladin = loadSeedFile().spells().stream()
                .filter(s -> s.classes().contains("paladin")).toList();
        assertThat(paladin).hasSize(31);
        assertThat(paladin).allSatisfy(s -> assertThat(s.level()).as("level of '%s'", s.name()).isBetween(1, 5));
    }

    @Test
    void everyCasterClassHasCantripsExceptHalfCasters() throws IOException {
        Set<String> withCantrips = new HashSet<>();
        for (SeedSpell spell : loadSeedFile().spells()) {
            if (spell.level() == 0) withCantrips.addAll(spell.classes());
        }
        assertThat(withCantrips)
                .containsExactlyInAnyOrder("bard", "cleric", "druid", "sorcerer", "warlock", "wizard");
    }

    // Pinned to curation/spells/report.md's "Spells without a class" section:
    // every seeded spell is on at least one base class list.
    @Test
    void spellsWithoutAClassAreTheReportedOnes() throws IOException {
        List<String> classless = loadSeedFile().spells().stream()
                .filter(s -> s.classes().isEmpty()).map(SeedSpell::name).toList();
        assertThat(classless).isEmpty();
    }

    @Test
    void noDamageRowHasNoneDieWithNonZeroAmount() throws IOException {
        SeedSpellFile file = loadSeedFile();
        for (SeedSpell spell : file.spells()) {
            spell.damages().forEach(damage -> {
                if (damage.die() == DamageDie.NONE) {
                    assertThat(damage.amount())
                            .as("'%s': a DamageDie.NONE row must carry amount == 0 (flat damage only)", spell.name())
                            .isZero();
                }
            });
        }
    }

    @Test
    void upcastRowLevelsAreLegalAndUnique() throws IOException {
        SeedSpellFile file = loadSeedFile();
        for (SeedSpell spell : file.spells()) {
            List<SeedUpcastRow> rows = spell.upcastRows();

            if (spell.level() == 9) {
                assertThat(rows).as("'%s' is a 9th-level spell; it cannot have upcast rows", spell.name()).isEmpty();
                continue;
            }

            int minLevel = spell.level() == 0 ? 2 : spell.level() + 1;
            int maxLevel = spell.level() == 0 ? 20 : 9;

            Set<Integer> seenLevels = new HashSet<>();
            for (SeedUpcastRow row : rows) {
                assertThat(row.level())
                        .as("'%s' upcast row level %d out of legal range [%d, %d]",
                                spell.name(), row.level(), minLevel, maxLevel)
                        .isBetween(minLevel, maxLevel);
                boolean firstTimeSeen = seenLevels.add(row.level());
                if (!firstTimeSeen) {
                    fail("'%s' has a duplicate upcast row for level %d", spell.name(), row.level());
                }
            }
        }
    }
}
