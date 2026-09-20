package org.wolvitor.Spells.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.entities.SpellUpcastRow;
import org.wolvitor.dtos.Spells.SpellDTO;
import org.wolvitor.enums.DamageDie;

import static org.assertj.core.api.Assertions.assertThat;

class SpellManagementUpcastTest {

    @Test
    void theDtoCarriesUpcastRowsInLevelOrder() {
        Spell fireball = new Spell();
        fireball.setLevel(3);
        SpellUpcastRow ninth = new SpellUpcastRow();
        ninth.setLevel(9);
        ninth.setDieAmount(14);
        SpellUpcastRow fourth = new SpellUpcastRow();
        fourth.setLevel(4);
        fourth.setDieAmount(9);
        fourth.setDieType(DamageDie.D6);
        fireball.getUpcastRows().add(ninth);
        fireball.getUpcastRows().add(fourth);

        SpellDTO dto = SpellManagementService.toDto(fireball);

        assertThat(dto.getUpcastRows()).hasSize(2);
        assertThat(dto.getUpcastRows().get(0).getLevel()).isEqualTo(4);
        assertThat(dto.getUpcastRows().get(1).getLevel()).isEqualTo(9);
    }

    @Test
    void anUnsetColumnStaysNullOnTheWire() {
        Spell spell = new Spell();
        SpellUpcastRow row = new SpellUpcastRow();
        row.setLevel(4);
        row.setDieAmount(9);
        spell.getUpcastRows().add(row);

        SpellDTO dto = SpellManagementService.toDto(spell);

        assertThat(dto.getUpcastRows().get(0).getFlatDamage()).isNull();
        assertThat(dto.getUpcastRows().get(0).getConcentration()).isNull();
    }

    @Test
    void aSpellWithNoUpcastRowsSerialisesAnEmptyList() {
        assertThat(SpellManagementService.toDto(new Spell()).getUpcastRows()).isEmpty();
    }
}
