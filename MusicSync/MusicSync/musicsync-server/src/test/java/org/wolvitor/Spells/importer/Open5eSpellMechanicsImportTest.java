package org.wolvitor.Spells.importer;

import org.junit.jupiter.api.Test;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.SpellClassification;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class Open5eSpellMechanicsImportTest {

    private static Open5eSpellDTO source(String name) {
        Open5eSpellDTO dto = new Open5eSpellDTO();
        dto.setName(name);
        return dto;
    }

    @Test
    void mapsAnAttackSpell() {
        Open5eSpellDTO acidArrow = source("Acid Arrow");
        acidArrow.setAttackRoll(true);
        acidArrow.setSavingThrowAbility("");
        acidArrow.setDamageRoll("4d4");
        acidArrow.setDamageTypes(List.of("acid"));

        Spell spell = Open5eSpellImportService.toMechanics(acidArrow, new Spell());

        assertThat(spell.isAttackRoll()).isTrue();
        assertThat(spell.getSaveAbility()).isNull();
        assertThat(spell.getClassification()).isEqualTo(SpellClassification.ATTACK);
        assertThat(spell.getDamages()).hasSize(1);
        assertThat(spell.getDamages().get(0).getAmount()).isEqualTo(4);
        assertThat(spell.getDamages().get(0).getDie()).isEqualTo(DamageDie.D4);
        assertThat(spell.getDamages().get(0).getDamageType()).isEqualTo(DamageTypes.ACID);
        assertThat(spell.getDamages().get(0).getSpell()).isSameAs(spell);
    }

    @Test
    void mapsASaveAbilityFromOpen5esLowercaseName() {
        Open5eSpellDTO fireball = source("Fireball");
        fireball.setSavingThrowAbility("dexterity");

        Spell spell = Open5eSpellImportService.toMechanics(fireball, new Spell());

        assertThat(spell.getSaveAbility()).isEqualTo(Ability.DEX);
        assertThat(spell.getClassification()).isEqualTo(SpellClassification.SAVE);
    }

    // Contagion is one of the four SRD spells carrying both.
    @Test
    void mapsASpellThatIsBothAttackAndSave() {
        Open5eSpellDTO contagion = source("Contagion");
        contagion.setAttackRoll(true);
        contagion.setSavingThrowAbility("constitution");

        Spell spell = Open5eSpellImportService.toMechanics(contagion, new Spell());

        assertThat(spell.getClassification()).isEqualTo(SpellClassification.BOTH);
    }

    // Glyph of Warding lists five damage types for a single 5d8 roll, but the
    // spell text is explicit that only one applies: "A creature takes 5d8
    // acid, cold, fire, lightning, or thunder damage on a failed saving
    // throw (your choice when you create the glyph)". Importing one row per
    // listed type previously turned this into 25d8 -- five times the real
    // damage. The array means "choose one", so exactly one row is correct;
    // do not "fix" this back to one-row-per-type.
    @Test
    void aMultiTypeSpellBecomesASingleDamageRowUsingTheFirstType() {
        Open5eSpellDTO glyph = source("Glyph of Warding");
        glyph.setDamageRoll("5d8");
        glyph.setDamageTypes(List.of("acid", "cold", "fire", "lightning", "thunder"));

        Spell spell = Open5eSpellImportService.toMechanics(glyph, new Spell());

        assertThat(spell.getDamages()).hasSize(1);
        assertThat(spell.getDamages().get(0).getAmount()).isEqualTo(5);
        assertThat(spell.getDamages().get(0).getDie()).isEqualTo(DamageDie.D8);
        assertThat(spell.getDamages().get(0).getDamageType()).isEqualTo(DamageTypes.ACID);
    }

    // If the first listed type isn't one Damage/DamageTypes recognises, the
    // next recognised type in the array becomes the row -- "first" means
    // first *usable* entry, not literally index 0, so one unrecognised type
    // (a homebrew addition upstream, a new SRD type, a typo) doesn't zero
    // out a spell that has a perfectly good second choice.
    @Test
    void aMultiTypeSpellSkipsAnUnrecognisedFirstTypeAndUsesTheNextOne() {
        Open5eSpellDTO glyph = source("Glyph of Warding");
        glyph.setDamageRoll("5d8");
        glyph.setDamageTypes(List.of("chaos", "cold", "fire"));

        Spell spell = Open5eSpellImportService.toMechanics(glyph, new Spell());

        assertThat(spell.getDamages()).hasSize(1);
        assertThat(spell.getDamages().get(0).getDamageType()).isEqualTo(DamageTypes.COLD);
    }

    @Test
    void aSpellWithNoDamageRollGetsNoDamageRows() {
        Open5eSpellDTO alarm = source("Alarm");
        alarm.setDamageRoll("");

        assertThat(Open5eSpellImportService.toMechanics(alarm, new Spell()).getDamages()).isEmpty();
    }

    // Re-running the import must not accumulate duplicate rows on a spell
    // that already has them.
    @Test
    void reimportingReplacesDamageRowsRatherThanAppending() {
        Open5eSpellDTO fireball = source("Fireball");
        fireball.setDamageRoll("8d6");
        fireball.setDamageTypes(List.of("fire"));
        Spell existing = new Spell();

        Open5eSpellImportService.toMechanics(fireball, existing);
        Open5eSpellImportService.toMechanics(fireball, existing);

        assertThat(existing.getDamages()).hasSize(1);
    }

    @Test
    void anUnrecognisedDamageTypeIsSkippedRatherThanFailingTheImport() {
        Open5eSpellDTO odd = source("Homebrewish");
        odd.setDamageRoll("1d6");
        odd.setDamageTypes(List.of("chaos"));

        assertThat(Open5eSpellImportService.toMechanics(odd, new Spell()).getDamages()).isEmpty();
    }
}
