package org.wolvitor.CharacterSheet.utils;

import org.junit.jupiter.api.Test;
import org.wolvitor.enums.ProficencyLevel;

import static org.assertj.core.api.Assertions.assertThat;

class CharacterMathTest {

    @Test
    void anEvenScoreModifiesExactly() {
        assertThat(CharacterMath.abilityModifier(18)).isEqualTo(4);
        assertThat(CharacterMath.abilityModifier(10)).isEqualTo(0);
    }

    @Test
    void anOddScoreRoundsItsModifierDown() {
        // Standard D&D rounding: 6-7 = -2, not -1 or -2.5 -- this guards
        // against plain integer division (which truncates toward zero and
        // would wrongly give -1 here).
        assertThat(CharacterMath.abilityModifier(7)).isEqualTo(-2);
        assertThat(CharacterMath.abilityModifier(9)).isEqualTo(-1);
        assertThat(CharacterMath.abilityModifier(15)).isEqualTo(2);
    }

    @Test
    void aScoreOfOneIsTheLowestNegativeModifier() {
        assertThat(CharacterMath.abilityModifier(1)).isEqualTo(-5);
    }

    @Test
    void proficiencyScalingMatchesEachLevel() {
        assertThat(CharacterMath.proficiencyScaledBonus(ProficencyLevel.NONE, 4)).isZero();
        assertThat(CharacterMath.proficiencyScaledBonus(ProficencyLevel.FULL, 4)).isEqualTo(4);
        assertThat(CharacterMath.proficiencyScaledBonus(ProficencyLevel.EXPERTISE, 4)).isEqualTo(8);
    }

    @Test
    void halfProficiencyRoundsDown() {
        assertThat(CharacterMath.proficiencyScaledBonus(ProficencyLevel.HALF, 5)).isEqualTo(2);
        assertThat(CharacterMath.proficiencyScaledBonus(ProficencyLevel.HALF, 4)).isEqualTo(2);
    }
}
