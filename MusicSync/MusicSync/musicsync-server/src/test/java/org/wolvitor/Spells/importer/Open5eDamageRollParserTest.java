package org.wolvitor.Spells.importer;

import org.junit.jupiter.api.Test;
import org.wolvitor.enums.DamageDie;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class Open5eDamageRollParserTest {

    @Test
    void parsesPlainDice() {
        Open5eDamageRollParser.ParsedDamageRoll parsed = Open5eDamageRollParser.parse("4d4").orElseThrow();

        assertThat(parsed.amount()).isEqualTo(4);
        assertThat(parsed.die()).isEqualTo(DamageDie.D4);
        assertThat(parsed.flatDamage()).isNull();
    }

    @Test
    void parsesDicePlusFlatDamage() {
        Open5eDamageRollParser.ParsedDamageRoll parsed = Open5eDamageRollParser.parse("10d6+40").orElseThrow();

        assertThat(parsed.amount()).isEqualTo(10);
        assertThat(parsed.die()).isEqualTo(DamageDie.D6);
        assertThat(parsed.flatDamage()).isEqualTo(40);
    }

    // Open5e emits a bare number for flat-only damage. DamageDie.NONE
    // exists for exactly this case.
    @Test
    void parsesABareNumberAsFlatOnlyDamage() {
        Open5eDamageRollParser.ParsedDamageRoll parsed = Open5eDamageRollParser.parse("20").orElseThrow();

        assertThat(parsed.amount()).isZero();
        assertThat(parsed.die()).isEqualTo(DamageDie.NONE);
        assertThat(parsed.flatDamage()).isEqualTo(20);
    }

    @Test
    void toleratesSurroundingWhitespace() {
        assertThat(Open5eDamageRollParser.parse(" 8d6 ").orElseThrow().die()).isEqualTo(DamageDie.D6);
    }

    // The overwhelming majority of SRD spells (258 of 319) have no damage
    // roll at all, and the field arrives as "" rather than null.
    @Test
    void returnsEmptyForAnAbsentDamageRoll() {
        assertThat(Open5eDamageRollParser.parse("")).isEmpty();
        assertThat(Open5eDamageRollParser.parse(null)).isEmpty();
        assertThat(Open5eDamageRollParser.parse("   ")).isEmpty();
    }

    // A die size DamageDie cannot express must not be silently coerced to
    // the nearest one -- better to import nothing and let the curation
    // pass flag it.
    @Test
    void returnsEmptyForAnUnsupportedDieSize() {
        assertThat(Open5eDamageRollParser.parse("1d100")).isEmpty();
    }

    @Test
    void returnsEmptyForUnparseableText() {
        assertThat(Open5eDamageRollParser.parse("see description")).isEmpty();
    }
}
