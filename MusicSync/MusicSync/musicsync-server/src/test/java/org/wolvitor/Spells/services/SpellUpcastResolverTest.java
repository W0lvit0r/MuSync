package org.wolvitor.Spells.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.entities.SpellUpcastRow;
import org.wolvitor.dtos.Spells.ResolvedUpcastDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.DurationUnit;
import org.wolvitor.enums.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class SpellUpcastResolverTest {

    private final SpellUpcastResolver resolver = new SpellUpcastResolver();

    private static Spell fireball() {
        Spell spell = new Spell();
        spell.setLevel(3);
        Damage damage = new Damage();
        damage.setSpell(spell);
        damage.setAmount(8);
        damage.setDie(DamageDie.D6);
        damage.setDamageType(DamageTypes.FIRE);
        spell.getDamages().add(damage);
        return spell;
    }

    private static SpellUpcastRow row(Spell spell, int level) {
        SpellUpcastRow row = new SpellUpcastRow();
        row.setSpell(spell);
        row.setLevel(level);
        spell.getUpcastRows().add(row);
        return row;
    }

    // A spell with every column the resolver reads set to a distinct
    // non-default value, so a row that leaves a column alone can be told
    // apart from one that zeroes or blanks it.
    private static Spell everyColumnSet() {
        Spell spell = new Spell();
        spell.setLevel(1);
        spell.setTargetCount(2);
        spell.setDuration(10);
        spell.setDurationUnit(DurationUnit.MINUTE);
        spell.setAreaOfEffectSize(20);
        spell.setConcentration(true);
        Damage damage = new Damage();
        damage.setSpell(spell);
        damage.setAmount(4);
        damage.setDie(DamageDie.D8);
        damage.setBaseDamage(5);
        damage.setCastQuantity(3);
        damage.setDamageType(DamageTypes.FORCE);
        spell.getDamages().add(damage);
        return spell;
    }

    @Test
    void atTheBaseLevelTheSpellsOwnValuesApply() {
        ResolvedUpcastDTO resolved = resolver.resolveAt(fireball(), 3);

        assertThat(resolved.getDieAmount()).isEqualTo(8);
        assertThat(resolved.getDieType()).isEqualTo(DamageDie.D6);
    }

    @Test
    void aRowAtTheRequestedLevelApplies() {
        Spell fireball = fireball();
        row(fireball, 4).setDieAmount(9);

        assertThat(resolver.resolveAt(fireball, 4).getDieAmount()).isEqualTo(9);
    }

    // Carry-forward: a row at 4 still applies at 5 when nothing at 5
    // supersedes it.
    @Test
    void anEarlierRowCarriesForwardToAHigherLevel() {
        Spell fireball = fireball();
        row(fireball, 4).setDieAmount(9);

        assertThat(resolver.resolveAt(fireball, 6).getDieAmount()).isEqualTo(9);
    }

    @Test
    void aLaterRowSupersedesAnEarlierOne() {
        Spell fireball = fireball();
        row(fireball, 4).setDieAmount(9);
        row(fireball, 5).setDieAmount(10);

        assertThat(resolver.resolveAt(fireball, 5).getDieAmount()).isEqualTo(10);
    }

    // @OrderBy("level ASC") orders the collection only when Hibernate
    // loads it from the database. A Spell built in memory -- which is how
    // the Open5e importer constructs one, and how every fixture here is
    // built -- arrives in insertion order, so the resolver must sort.
    // Rows are added descending and each changes a different column, so a
    // reversal shows up as the wrong value on both.
    @Test
    void rowsApplyInAscendingLevelOrderWhateverOrderTheyWereAddedIn() {
        Spell fireball = fireball();
        SpellUpcastRow fifth = row(fireball, 5);
        fifth.setDieAmount(10);
        fifth.setTargetCount(3);
        SpellUpcastRow fourth = row(fireball, 4);
        fourth.setDieAmount(9);
        fourth.setTargetCount(2);

        ResolvedUpcastDTO resolved = resolver.resolveAt(fireball, 6);

        assertThat(resolved.getDieAmount()).isEqualTo(10);
        assertThat(resolved.getTargetCount()).isEqualTo(3);
    }

    @Test
    void rowsAboveTheRequestedLevelAreIgnored() {
        Spell fireball = fireball();
        row(fireball, 4).setDieAmount(9);
        row(fireball, 9).setDieAmount(14);

        assertThat(resolver.resolveAt(fireball, 4).getDieAmount()).isEqualTo(9);
    }

    // The single most important test in this file. A row that changes only
    // the die amount must not blank out the die type, and must not read as
    // "flat damage 0".
    @Test
    void aNullColumnMeansUnchangedNotZero() {
        Spell fireball = fireball();
        fireball.getDamages().get(0).setBaseDamage(3);
        SpellUpcastRow fourth = row(fireball, 4);
        fourth.setDieAmount(9);
        fourth.setFlatDamage(null);

        ResolvedUpcastDTO resolved = resolver.resolveAt(fireball, 4);

        assertThat(resolved.getDieAmount()).isEqualTo(9);
        assertThat(resolved.getDieType()).isEqualTo(DamageDie.D6);
        assertThat(resolved.getFlatDamage()).isEqualTo(3);
    }

    // The same rule, but held against EVERY column at once rather than the
    // two the test above happens to exercise. An applicable row that sets
    // nothing must leave the whole base intact: a column read as zero,
    // blanked, or defaulted shows up here.
    @Test
    void anApplicableRowThatSetsNothingLeavesEveryColumnUnchanged() {
        Spell spell = everyColumnSet();
        row(spell, 3);

        ResolvedUpcastDTO resolved = resolver.resolveAt(spell, 5);

        assertThat(resolved.getDieAmount()).isEqualTo(4);
        assertThat(resolved.getDieType()).isEqualTo(DamageDie.D8);
        assertThat(resolved.getFlatDamage()).isEqualTo(5);
        assertThat(resolved.getQuantityOfCasts()).isEqualTo(3);
        assertThat(resolved.getTargetCount()).isEqualTo(2);
        assertThat(resolved.getDuration()).isEqualTo(10);
        assertThat(resolved.getDurationUnit()).isEqualTo(DurationUnit.MINUTE);
        assertThat(resolved.getAreaSize()).isEqualTo(20);
        assertThat(resolved.getConcentration()).isTrue();
    }

    // The converse, and the guard against a column the resolver forgets to
    // carry across at all: every column set on the row must reach the
    // result. concentration is set to FALSE on purpose -- a non-null false
    // must still overwrite a true base.
    @Test
    void aRowThatSetsEveryColumnOverwritesEveryColumn() {
        Spell spell = everyColumnSet();
        SpellUpcastRow third = row(spell, 3);
        third.setDieAmount(7);
        third.setDieType(DamageDie.D12);
        third.setFlatDamage(9);
        third.setQuantityOfCasts(1);
        third.setTargetCount(6);
        third.setDuration(1);
        third.setDurationUnit(DurationUnit.HOUR);
        third.setAreaSize(40);
        third.setConcentration(false);

        ResolvedUpcastDTO resolved = resolver.resolveAt(spell, 3);

        assertThat(resolved.getDieAmount()).isEqualTo(7);
        assertThat(resolved.getDieType()).isEqualTo(DamageDie.D12);
        assertThat(resolved.getFlatDamage()).isEqualTo(9);
        assertThat(resolved.getQuantityOfCasts()).isEqualTo(1);
        assertThat(resolved.getTargetCount()).isEqualTo(6);
        assertThat(resolved.getDuration()).isEqualTo(1);
        assertThat(resolved.getDurationUnit()).isEqualTo(DurationUnit.HOUR);
        assertThat(resolved.getAreaSize()).isEqualTo(40);
        assertThat(resolved.getConcentration()).isFalse();
    }

    // Threshold semantics, which an interval formula could not express:
    // 1 minute at base, 1 hour from 3, 1 day from 5.
    @Test
    void sparseRowsExpressDurationThresholds() {
        Spell spell = new Spell();
        spell.setLevel(1);
        spell.setDuration(1);
        spell.setDurationUnit(DurationUnit.MINUTE);
        SpellUpcastRow third = row(spell, 3);
        third.setDuration(1);
        third.setDurationUnit(DurationUnit.HOUR);
        SpellUpcastRow fifth = row(spell, 5);
        fifth.setDuration(1);
        fifth.setDurationUnit(DurationUnit.DAY);

        assertThat(resolver.resolveAt(spell, 2).getDurationUnit()).isEqualTo(DurationUnit.MINUTE);
        assertThat(resolver.resolveAt(spell, 4).getDurationUnit()).isEqualTo(DurationUnit.HOUR);
        assertThat(resolver.resolveAt(spell, 9).getDurationUnit()).isEqualTo(DurationUnit.DAY);
    }

    // Magic Missile: base 3 darts, one more per slot level above 1st.
    @Test
    void targetCountCarriesForwardFromTheSpellsBase() {
        Spell magicMissile = new Spell();
        magicMissile.setLevel(1);
        magicMissile.setTargetCount(3);
        row(magicMissile, 2).setTargetCount(4);

        assertThat(resolver.resolveAt(magicMissile, 1).getTargetCount()).isEqualTo(3);
        assertThat(resolver.resolveAt(magicMissile, 3).getTargetCount()).isEqualTo(4);
    }

    // A cantrip's rows are keyed by CHARACTER level, not slot level. The
    // resolver does not need to know which -- the caller passes the right
    // number -- which holds only because nothing here floors the level at
    // the spell's own level. A cantrip sits at level 0 and its first row
    // is at character level 5.
    @Test
    void aCantripResolvesByCharacterLevel() {
        Spell acidSplash = new Spell();
        acidSplash.setLevel(0);
        Damage damage = new Damage();
        damage.setSpell(acidSplash);
        damage.setAmount(1);
        damage.setDie(DamageDie.D6);
        acidSplash.getDamages().add(damage);
        row(acidSplash, 5).setDieAmount(2);
        row(acidSplash, 11).setDieAmount(3);

        assertThat(resolver.resolveAt(acidSplash, 4).getDieAmount()).isEqualTo(1);
        assertThat(resolver.resolveAt(acidSplash, 10).getDieAmount()).isEqualTo(2);
        assertThat(resolver.resolveAt(acidSplash, 20).getDieAmount()).isEqualTo(3);
    }

    // The mirror of the cantrip case: a levelled spell asked for below its
    // own level resolves to its base rather than being floored, clamped or
    // rejected. Fireball is a 3rd-level spell; nothing here reads level 3
    // as a starting point.
    @Test
    void aLevelBelowTheSpellsOwnLevelResolvesToTheBase() {
        Spell fireball = fireball();
        row(fireball, 4).setDieAmount(9);

        assertThat(resolver.resolveAt(fireball, 1).getDieAmount()).isEqualTo(8);
    }

    @Test
    void aSpellWithNoUpcastRowsResolvesToItsBaseAtEveryLevel() {
        Spell fireball = fireball();

        assertThat(resolver.resolveAt(fireball, 9).getDieAmount()).isEqualTo(8);
    }

    @Test
    void aSpellWithNoDamageResolvesWithNullDamageFields() {
        Spell alarm = new Spell();
        alarm.setLevel(1);

        ResolvedUpcastDTO resolved = resolver.resolveAt(alarm, 3);

        assertThat(resolved.getDieAmount()).isNull();
        assertThat(resolved.getDieType()).isNull();
        assertThat(resolved.getFlatDamage()).isNull();
        assertThat(resolved.getQuantityOfCasts()).isNull();
    }

    // Bonus-damage rows (ability modifier, proficiency bonus) are not the
    // spell's base dice and must not be mistaken for them.
    @Test
    void theBaseDiceComeFromTheSpellsOwnLiteralDamageRow() {
        Spell spell = new Spell();
        spell.setLevel(1);
        Damage dice = new Damage();
        dice.setSpell(spell);
        dice.setAmount(2);
        dice.setDie(DamageDie.D8);
        dice.setDamageType(DamageTypes.RADIANT);
        Damage bonus = new Damage();
        bonus.setSpell(spell);
        bonus.setAmount(0);
        bonus.setDie(DamageDie.NONE);
        bonus.setValueSource(ValueSource.ABILITY_MODIFIER);
        bonus.setAbilityRef(Ability.CHA);
        spell.getDamages().add(dice);
        spell.getDamages().add(bonus);

        ResolvedUpcastDTO resolved = resolver.resolveAt(spell, 1);

        assertThat(resolved.getDieAmount()).isEqualTo(2);
        assertThat(resolved.getDieType()).isEqualTo(DamageDie.D8);
    }

    // Nothing orders a bonus row after the dice row: the homebrew API
    // stores the client's damage list in the order it arrives
    // (SpellManagementService.applyDamages), so a bonus row can sit first.
    // Taking damages.get(0) blindly would resolve this spell to 0 dice of
    // DamageDie.NONE.
    @Test
    void aLeadingBonusDamageRowIsNotMistakenForTheBaseDice() {
        Spell spell = new Spell();
        spell.setLevel(1);
        Damage bonus = new Damage();
        bonus.setSpell(spell);
        bonus.setAmount(0);
        bonus.setDie(DamageDie.NONE);
        bonus.setValueSource(ValueSource.ABILITY_MODIFIER);
        bonus.setAbilityRef(Ability.CHA);
        Damage dice = new Damage();
        dice.setSpell(spell);
        dice.setAmount(2);
        dice.setDie(DamageDie.D8);
        dice.setBaseDamage(4);
        dice.setDamageType(DamageTypes.RADIANT);
        spell.getDamages().add(bonus);
        spell.getDamages().add(dice);

        ResolvedUpcastDTO resolved = resolver.resolveAt(spell, 1);

        assertThat(resolved.getDieAmount()).isEqualTo(2);
        assertThat(resolved.getDieType()).isEqualTo(DamageDie.D8);
        assertThat(resolved.getFlatDamage()).isEqualTo(4);
    }

    // A spell whose only damage is a per-character bonus has no dice of
    // its own, so the damage columns resolve to null rather than to the
    // bonus row's placeholder zero.
    @Test
    void aSpellWithOnlyBonusDamageHasNoBaseDice() {
        Spell spell = new Spell();
        spell.setLevel(1);
        Damage bonus = new Damage();
        bonus.setSpell(spell);
        bonus.setAmount(0);
        bonus.setDie(DamageDie.NONE);
        bonus.setValueSource(ValueSource.PROFICIENCY_BONUS);
        spell.getDamages().add(bonus);

        ResolvedUpcastDTO resolved = resolver.resolveAt(spell, 1);

        assertThat(resolved.getDieAmount()).isNull();
        assertThat(resolved.getDieType()).isNull();
    }

    // The same trap as the leading-bonus case, through the other door. A
    // flat "+2 fire" bonus is LITERAL damage -- valueSource stays FLAT --
    // but DamageDie.NONE means it rolls nothing, so it is still not the
    // spell's dice. Screening only on valueSource would resolve this
    // spell to 0 dice of NONE and discard the real 2d8.
    @Test
    void aLeadingFlatBonusRowIsNotMistakenForTheBaseDice() {
        Spell spell = new Spell();
        spell.setLevel(1);
        Damage flatBonus = new Damage();
        flatBonus.setSpell(spell);
        flatBonus.setAmount(0);
        flatBonus.setDie(DamageDie.NONE);
        flatBonus.setBaseDamage(2);
        flatBonus.setDamageType(DamageTypes.FIRE);
        Damage dice = new Damage();
        dice.setSpell(spell);
        dice.setAmount(2);
        dice.setDie(DamageDie.D8);
        dice.setDamageType(DamageTypes.RADIANT);
        spell.getDamages().add(flatBonus);
        spell.getDamages().add(dice);

        ResolvedUpcastDTO resolved = resolver.resolveAt(spell, 1);

        assertThat(resolved.getDieAmount()).isEqualTo(2);
        assertThat(resolved.getDieType()).isEqualTo(DamageDie.D8);
    }

    // The fallback the rule above must not break: a spell whose damage is
    // genuinely flat-only has no die to prefer, and still resolves. This
    // is the shape Open5eDamageRollParser produces for a bare "20".
    @Test
    void aFlatDamageOnlySpellStillResolvesItsFlatDamage() {
        Spell spell = new Spell();
        spell.setLevel(1);
        Damage flat = new Damage();
        flat.setSpell(spell);
        flat.setAmount(0);
        flat.setDie(DamageDie.NONE);
        flat.setBaseDamage(20);
        flat.setDamageType(DamageTypes.NECROTIC);
        spell.getDamages().add(flat);

        ResolvedUpcastDTO resolved = resolver.resolveAt(spell, 1);

        assertThat(resolved.getFlatDamage()).isEqualTo(20);
        assertThat(resolved.getDieType()).isEqualTo(DamageDie.NONE);
    }
}
