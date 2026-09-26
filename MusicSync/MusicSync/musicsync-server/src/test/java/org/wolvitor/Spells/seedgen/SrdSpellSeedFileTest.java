package org.wolvitor.Spells.seedgen;

import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.util.Set;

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
        ObjectMapper mapper = new ObjectMapper();
        try (InputStream in = SrdSpellSeedFileTest.class.getResourceAsStream("/seed/srd-spells.json")) {
            assertThat(in)
                    .as("seed/srd-spells.json must exist on the classpath (generate it with SeedFileGenerator)")
                    .isNotNull();
            return mapper.readValue(in, SeedSpellFile.class);
        }
    }

    @Test
    void versionIsOne() throws IOException {
        SeedSpellFile file = loadSeedFile();
        assertThat(file.version()).isEqualTo(1);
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

    @Test
    void everyCurationNoteIsNonBlank() throws IOException {
        SeedSpellFile file = loadSeedFile();
        for (SeedSpell spell : file.spells()) {
            assertThat(spell.curationNote())
                    .as("curationNote for '%s'", spell.name())
                    .isNotNull()
                    .isNotBlank();
        }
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
