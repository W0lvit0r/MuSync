package org.wolvitor.Spells.entities;

import org.junit.jupiter.api.Test;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.SpellClassification;

import static org.assertj.core.api.Assertions.assertThat;

class SpellMechanicsTest {

    @Test
    void aFreshSpellIsClassifiedAsOther() {
        assertThat(new Spell().getClassification()).isEqualTo(SpellClassification.OTHER);
    }

    @Test
    void anAttackSpellIsClassifiedAsAttack() {
        Spell spell = new Spell();
        spell.setAttackRoll(true);

        assertThat(spell.getClassification()).isEqualTo(SpellClassification.ATTACK);
    }

    @Test
    void aSaveSpellIsClassifiedAsSave() {
        Spell spell = new Spell();
        spell.setSaveAbility(Ability.DEX);

        assertThat(spell.getClassification()).isEqualTo(SpellClassification.SAVE);
    }

    @Test
    void aSpellWithBothIsClassifiedAsBoth() {
        Spell contagion = new Spell();
        contagion.setAttackRoll(true);
        contagion.setSaveAbility(Ability.CON);

        assertThat(contagion.getClassification()).isEqualTo(SpellClassification.BOTH);
    }

    @Test
    void damagesStartEmptyRatherThanNull() {
        assertThat(new Spell().getDamages()).isEmpty();
    }
}
