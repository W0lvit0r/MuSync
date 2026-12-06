package org.wolvitor.Spells.entities;

import org.junit.jupiter.api.Test;
import org.wolvitor.enums.DamageDie;

import static org.assertj.core.api.Assertions.assertThat;

class SpellUpcastRowTest {

    @Test
    void upcastRowsStartEmptyRatherThanNull() {
        assertThat(new Spell().getUpcastRows()).isEmpty();
    }

    @Test
    void targetCountDefaultsToOne() {
        assertThat(new Spell().getTargetCount()).isEqualTo(1);
    }

    // Every column is nullable on purpose: a row sets only what changes at
    // that level. A null means "unchanged", which is why none of these can
    // be a primitive -- a primitive int would read as a real 0.
    @Test
    void anUnsetColumnIsNullRatherThanZero() {
        SpellUpcastRow row = new SpellUpcastRow();
        row.setLevel(4);
        row.setDieAmount(9);

        assertThat(row.getDieAmount()).isEqualTo(9);
        assertThat(row.getFlatDamage()).isNull();
        assertThat(row.getTargetCount()).isNull();
        assertThat(row.getConcentration()).isNull();
        assertThat(row.getDieType()).isNull();
    }

    @Test
    void aRowCanCarryEveryColumn() {
        SpellUpcastRow row = new SpellUpcastRow();
        row.setLevel(5);
        row.setDieAmount(10);
        row.setDieType(DamageDie.D6);
        row.setFlatDamage(3);
        row.setQuantityOfCasts(2);
        row.setTargetCount(6);
        row.setAreaSize(20);
        row.setConcentration(Boolean.TRUE);

        assertThat(row.getLevel()).isEqualTo(5);
        assertThat(row.getDieType()).isEqualTo(DamageDie.D6);
        assertThat(row.getConcentration()).isTrue();
    }
}
