package org.wolvitor.PotionCraft.services;

import org.springframework.stereotype.Component;
import org.wolvitor.enums.DieType;

import java.util.Random;

@Component
public class DiceRoller {

    private final Random random = new Random();

    public int roll(DieType die) {
        return random.nextInt(die.getSides()) + 1;
    }
}
