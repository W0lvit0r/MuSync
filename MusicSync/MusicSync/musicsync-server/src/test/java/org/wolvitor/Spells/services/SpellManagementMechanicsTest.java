package org.wolvitor.Spells.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.dtos.Spells.SpellDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.SpellClassification;
import org.wolvitor.enums.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class SpellManagementMechanicsTest {

    @Test
    void theDtoCarriesTheDerivedClassification() {
        Spell contagion = new Spell();
        contagion.setName("Contagion");
        contagion.setAttackRoll(true);
        contagion.setSaveAbility(Ability.CON);

        SpellDTO dto = SpellManagementService.toDto(contagion);

        assertThat(dto.getClassification()).isEqualTo(SpellClassification.BOTH);
        assertThat(dto.isAttackRoll()).isTrue();
        assertThat(dto.getSaveAbility()).isEqualTo(Ability.CON);
    }

    @Test
    void theDtoCarriesDamageRowsIncludingBonusDamage() {
        Spell spell = new Spell();
        Damage dice = new Damage();
        dice.setDie(DamageDie.D6);
        dice.setAmount(1);
        dice.setDamageType(DamageTypes.FIRE);
        dice.setCastQuantity(3);
        Damage bonus = new Damage();
        bonus.setDie(DamageDie.NONE);
        bonus.setValueSource(ValueSource.ABILITY_MODIFIER);
        bonus.setAbilityRef(Ability.CHA);
        bonus.setDamageType(DamageTypes.FIRE);
        spell.getDamages().add(dice);
        spell.getDamages().add(bonus);

        SpellDTO dto = SpellManagementService.toDto(spell);

        assertThat(dto.getDamages()).hasSize(2);
        assertThat(dto.getDamages().get(0).getCastQuantity()).isEqualTo(3);
        assertThat(dto.getDamages().get(1).getValueSource()).isEqualTo(ValueSource.ABILITY_MODIFIER);
        assertThat(dto.getDamages().get(1).getAbilityRef()).isEqualTo(Ability.CHA);
    }

    @Test
    void healingIsCarriedAsAnOrdinaryDamageType() {
        Spell cureWounds = new Spell();
        Damage healing = new Damage();
        healing.setDie(DamageDie.D8);
        healing.setAmount(1);
        healing.setDamageType(DamageTypes.HEALING);
        cureWounds.getDamages().add(healing);

        SpellDTO dto = SpellManagementService.toDto(cureWounds);

        assertThat(dto.getDamages().get(0).getDamageType()).isEqualTo(DamageTypes.HEALING);
    }
}
