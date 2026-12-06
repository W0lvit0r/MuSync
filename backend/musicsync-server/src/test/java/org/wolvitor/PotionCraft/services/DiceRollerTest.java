package org.wolvitor.PotionCraft.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.RepeatedTest;
import org.wolvitor.enums.DieType;

import static org.assertj.core.api.Assertions.assertThat;

class DiceRollerTest {

    private final DiceRoller diceRoller = new DiceRoller();

    @RepeatedTest(50)
    void rollD6IsAlwaysBetweenOneAndSix() {
        int roll = diceRoller.roll(DieType.D6);
        assertThat(roll).isBetween(1, 6);
    }

    @RepeatedTest(50)
    void rollD4IsAlwaysBetweenOneAndFour() {
        int roll = diceRoller.roll(DieType.D4);
        assertThat(roll).isBetween(1, 4);
    }

    @RepeatedTest(50)
    void rollD10IsAlwaysBetweenOneAndTen() {
        int roll = diceRoller.roll(DieType.D10);
        assertThat(roll).isBetween(1, 10);
    }
}
