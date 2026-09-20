package org.wolvitor.Spells.importer;

import org.junit.jupiter.api.Test;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DurationUnit;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class Open5eUpcastImportTest {

    private static Open5eCastingOptionDTO option(String type) {
        Open5eCastingOptionDTO option = new Open5eCastingOptionDTO();
        option.setType(type);
        return option;
    }

    // Fireball's real payload: 9d6 at slot 4 through 14d6 at slot 9.
    @Test
    void mapsSlotLevelOptionsToUpcastRows() {
        Open5eSpellDTO fireball = new Open5eSpellDTO();
        Open5eCastingOptionDTO fourth = option("slot_level_4");
        fourth.setDamageRoll("9d6");
        Open5eCastingOptionDTO fifth = option("slot_level_5");
        fifth.setDamageRoll("10d6");
        fireball.setCastingOptions(List.of(option("default"), fourth, fifth));

        Spell spell = Open5eSpellImportService.toUpcastRows(fireball, new Spell());

        assertThat(spell.getUpcastRows()).hasSize(2);
        assertThat(spell.getUpcastRows().get(0).getLevel()).isEqualTo(4);
        assertThat(spell.getUpcastRows().get(0).getDieAmount()).isEqualTo(9);
        assertThat(spell.getUpcastRows().get(0).getDieType()).isEqualTo(DamageDie.D6);
        assertThat(spell.getUpcastRows().get(1).getLevel()).isEqualTo(5);
    }

    // Acid Splash's real payload: cantrip scaling keyed by character level.
    @Test
    void mapsPlayerLevelOptionsToUpcastRows() {
        Open5eSpellDTO acidSplash = new Open5eSpellDTO();
        Open5eCastingOptionDTO fifth = option("player_level_5");
        fifth.setDamageRoll("2d6");
        acidSplash.setCastingOptions(List.of(option("default"), fifth));

        Spell spell = Open5eSpellImportService.toUpcastRows(acidSplash, new Spell());

        assertThat(spell.getUpcastRows()).hasSize(1);
        assertThat(spell.getUpcastRows().get(0).getLevel()).isEqualTo(5);
        assertThat(spell.getUpcastRows().get(0).getDieAmount()).isEqualTo(2);
    }

    // Magic Missile upcasts by target count, not damage.
    @Test
    void mapsTargetCountOnlyOptions() {
        Open5eSpellDTO magicMissile = new Open5eSpellDTO();
        Open5eCastingOptionDTO second = option("slot_level_2");
        second.setTargetCount(2);
        magicMissile.setCastingOptions(List.of(option("default"), second));

        Spell spell = Open5eSpellImportService.toUpcastRows(magicMissile, new Spell());

        assertThat(spell.getUpcastRows().get(0).getTargetCount()).isEqualTo(2);
        // Untouched columns must stay null so the resolver treats them as
        // unchanged rather than zeroing the spell's damage.
        assertThat(spell.getUpcastRows().get(0).getDieAmount()).isNull();
        assertThat(spell.getUpcastRows().get(0).getDieType()).isNull();
        assertThat(spell.getUpcastRows().get(0).getAreaSize()).isNull();
        assertThat(spell.getUpcastRows().get(0).getConcentration()).isNull();
    }

    // A threshold case like SpellUpcastRow's own canonical example ("1
    // minute at 1, 1 hour from 3, 1 day from 5") upcasts by duration alone,
    // with no damage, target count or area change at that level.
    @Test
    void mapsDurationOnlyOptions() {
        Open5eSpellDTO spell = new Open5eSpellDTO();
        Open5eCastingOptionDTO third = option("slot_level_3");
        third.setDuration("1 hour");
        spell.setCastingOptions(List.of(option("default"), third));

        Spell result = Open5eSpellImportService.toUpcastRows(spell, new Spell());

        // The row must survive changesNothing rather than being dropped --
        // duration is the only field this option sets.
        assertThat(result.getUpcastRows()).hasSize(1);
        assertThat(result.getUpcastRows().get(0).getLevel()).isEqualTo(3);
        assertThat(result.getUpcastRows().get(0).getDuration()).isEqualTo(1);
        assertThat(result.getUpcastRows().get(0).getDurationUnit()).isEqualTo(DurationUnit.HOUR);
        assertThat(result.getUpcastRows().get(0).getDieAmount()).isNull();
        assertThat(result.getUpcastRows().get(0).getDieType()).isNull();
        assertThat(result.getUpcastRows().get(0).getTargetCount()).isNull();
        assertThat(result.getUpcastRows().get(0).getAreaSize()).isNull();
        assertThat(result.getUpcastRows().get(0).getConcentration()).isNull();
    }

    // A blank duration ("" is Open5e's convention for "this option doesn't
    // set this field", same as damage_roll) must not be fed to the parser --
    // its own fallback for unparseable text is "0 instantaneous", which
    // would turn "not specified" into a guessed, wrong value.
    @Test
    void aBlankDurationOnACastingOptionStaysNull() {
        Open5eSpellDTO spell = new Open5eSpellDTO();
        Open5eCastingOptionDTO option = option("slot_level_2");
        option.setDuration("");
        option.setTargetCount(1);
        spell.setCastingOptions(List.of(option));

        Spell result = Open5eSpellImportService.toUpcastRows(spell, new Spell());

        assertThat(result.getUpcastRows().get(0).getDuration()).isNull();
        assertThat(result.getUpcastRows().get(0).getDurationUnit()).isNull();
    }

    // "special" is a real, non-blank value Open5e emits (Astral Projection)
    // that Open5eSpellRangeDurationParser cannot read. parseDuration's own
    // fallback for this is "0 instantaneous" -- a real value, not "unknown"
    // -- so using it here would fabricate a row claiming this level makes
    // the spell Instantaneous. tryParseDuration must report this as "not
    // parsed" instead, and with nothing else set on the option, the row
    // must be dropped by changesNothing rather than stored.
    @Test
    void anUnparseableDurationOnACastingOptionIsNotFabricatedAndDropsTheRow() {
        Open5eSpellDTO spell = new Open5eSpellDTO();
        Open5eCastingOptionDTO option = option("slot_level_4");
        option.setDuration("special");
        spell.setCastingOptions(List.of(option));

        Spell result = Open5eSpellImportService.toUpcastRows(spell, new Spell());

        assertThat(result.getUpcastRows()).isEmpty();
    }

    // Same unparseable duration, but with a target count also set so the
    // row survives changesNothing -- proving duration/durationUnit land as
    // null rather than the parser's "0 instantaneous" fallback, not merely
    // that the all-null case gets dropped.
    @Test
    void anUnparseableDurationLeavesBothDurationColumnsNull() {
        Open5eSpellDTO spell = new Open5eSpellDTO();
        Open5eCastingOptionDTO option = option("slot_level_4");
        option.setDuration("special");
        option.setTargetCount(3);
        spell.setCastingOptions(List.of(option));

        Spell result = Open5eSpellImportService.toUpcastRows(spell, new Spell());

        assertThat(result.getUpcastRows()).hasSize(1);
        assertThat(result.getUpcastRows().get(0).getTargetCount()).isEqualTo(3);
        assertThat(result.getUpcastRows().get(0).getDuration()).isNull();
        assertThat(result.getUpcastRows().get(0).getDurationUnit()).isNull();
    }

    // Open5e emits "" for a casting option that changes nothing -- Acid
    // Splash's player_level_2 through _4 are all empty. An empty row would
    // be indistinguishable from a real change to the resolver.
    @Test
    void optionsThatChangeNothingAreSkipped() {
        Open5eSpellDTO acidSplash = new Open5eSpellDTO();
        Open5eCastingOptionDTO empty = option("player_level_2");
        empty.setDamageRoll("");
        acidSplash.setCastingOptions(List.of(option("default"), empty));

        assertThat(Open5eSpellImportService.toUpcastRows(acidSplash, new Spell()).getUpcastRows()).isEmpty();
    }

    @Test
    void theDefaultAndRitualOptionsAreNotUpcastRows() {
        Open5eSpellDTO spell = new Open5eSpellDTO();
        Open5eCastingOptionDTO ritual = option("ritual");
        ritual.setDamageRoll("1d6");
        spell.setCastingOptions(List.of(option("default"), ritual));

        assertThat(Open5eSpellImportService.toUpcastRows(spell, new Spell()).getUpcastRows()).isEmpty();
    }

    @Test
    void aSpellWithNoCastingOptionsGetsNoRows() {
        Open5eSpellDTO spell = new Open5eSpellDTO();
        spell.setCastingOptions(null);

        assertThat(Open5eSpellImportService.toUpcastRows(spell, new Spell()).getUpcastRows()).isEmpty();
    }

    @Test
    void reimportingReplacesUpcastRowsRatherThanAppending() {
        Open5eSpellDTO fireball = new Open5eSpellDTO();
        Open5eCastingOptionDTO fourth = option("slot_level_4");
        fourth.setDamageRoll("9d6");
        fireball.setCastingOptions(List.of(fourth));
        Spell existing = new Spell();

        Open5eSpellImportService.toUpcastRows(fireball, existing);
        Open5eSpellImportService.toUpcastRows(fireball, existing);

        assertThat(existing.getUpcastRows()).hasSize(1);
    }

    @Test
    void anUnrecognisedOptionTypeIsSkipped() {
        Open5eSpellDTO spell = new Open5eSpellDTO();
        Open5eCastingOptionDTO odd = option("slot_level_banana");
        odd.setDamageRoll("1d6");
        spell.setCastingOptions(List.of(odd));

        assertThat(Open5eSpellImportService.toUpcastRows(spell, new Spell()).getUpcastRows()).isEmpty();
    }
}
