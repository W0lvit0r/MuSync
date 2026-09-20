package org.wolvitor.Spells;

import org.junit.jupiter.api.Test;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.SpellClassification;

import static org.assertj.core.api.Assertions.assertThat;

class SpellClassificationTest {

    @Test
    void anAttackRollWithNoSaveIsAnAttackSpell() {
        assertThat(SpellClassification.of(true, null)).isEqualTo(SpellClassification.ATTACK);
    }

    @Test
    void aSaveWithNoAttackRollIsASaveSpell() {
        assertThat(SpellClassification.of(false, Ability.DEX)).isEqualTo(SpellClassification.SAVE);
    }

    // Contagion, Ray of Enfeeblement, Plane Shift and Dispel Evil and Good
    // all land with an attack roll and then call for an ongoing save. A
    // three-way classification could not hold them; this is why the two
    // source fields are stored independently.
    @Test
    void anAttackRollWithASaveIsBoth() {
        assertThat(SpellClassification.of(true, Ability.CON)).isEqualTo(SpellClassification.BOTH);
    }

    @Test
    void neitherIsOther() {
        assertThat(SpellClassification.of(false, null)).isEqualTo(SpellClassification.OTHER);
    }
}
