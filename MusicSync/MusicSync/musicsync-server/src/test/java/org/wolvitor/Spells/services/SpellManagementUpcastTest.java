package org.wolvitor.Spells.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.entities.SpellUpcastRow;
import org.wolvitor.dtos.Spells.SpellDTO;
import org.wolvitor.dtos.Spells.SpellUpcastRowDTO;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DurationUnit;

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

    // SpellUpcastRowDTO has six boxed Integer columns (dieAmount,
    // flatDamage, quantityOfCasts, targetCount, duration, areaSize), four of
    // them positionally consecutive in the mapping this test guards. Every
    // value below is distinct on purpose: two columns sharing a value would
    // let a transposed pair (e.g. quantityOfCasts swapped with targetCount)
    // pass unnoticed, since neither assertion would change. Asserted one
    // getter at a time, by name, so a swap fails on the specific field it
    // corrupts rather than on a bulk/reflective comparison.
    @Test
    void everyColumnMapsToItsOwnFieldNotANeighbours() {
        Spell spell = new Spell();
        SpellUpcastRow row = new SpellUpcastRow();
        row.setLevel(5);
        row.setDieAmount(8);
        row.setDieType(DamageDie.D8);
        row.setFlatDamage(3);
        row.setQuantityOfCasts(2);
        row.setTargetCount(4);
        row.setDuration(60);
        row.setDurationUnit(DurationUnit.MINUTE);
        row.setAreaSize(15);
        row.setConcentration(true);
        spell.getUpcastRows().add(row);

        SpellUpcastRowDTO dto = SpellManagementService.toDto(spell).getUpcastRows().get(0);

        assertThat(dto.getLevel()).isEqualTo(5);
        assertThat(dto.getDieAmount()).isEqualTo(8);
        assertThat(dto.getDieType()).isEqualTo(DamageDie.D8);
        assertThat(dto.getFlatDamage()).isEqualTo(3);
        assertThat(dto.getQuantityOfCasts()).isEqualTo(2);
        assertThat(dto.getTargetCount()).isEqualTo(4);
        assertThat(dto.getDuration()).isEqualTo(60);
        assertThat(dto.getDurationUnit()).isEqualTo(DurationUnit.MINUTE);
        assertThat(dto.getAreaSize()).isEqualTo(15);
        assertThat(dto.getConcentration()).isTrue();
    }
}
