package org.wolvitor.Spells.services;

import org.springframework.stereotype.Service;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.entities.SpellUpcastRow;
import org.wolvitor.dtos.Spells.ResolvedUpcastDTO;
import org.wolvitor.enums.ValueSource;

import java.util.Comparator;

// Folds a spell's base values and its upcast rows into the values that
// apply at one cast level.
//
// `level` is a SLOT level for a levelled spell and a CHARACTER level for a
// cantrip. This class does not care which: the caller passes the right
// number, and nothing below floors it at the spell's own level -- a
// cantrip sits at level 0 with rows keyed 5/11/17, and clamping would
// break it. What this class does care about is that rows are applied in
// ascending order and that a null column is left alone.
@Service
public class SpellUpcastResolver {

    public ResolvedUpcastDTO resolveAt(Spell spell, int level) {
        ResolvedUpcastDTO resolved = baseOf(spell);

        // Sorted explicitly, not left to the collection's arrival order:
        // Spell.upcastRows carries @OrderBy("level ASC"), which Hibernate
        // honours only when it loads the collection from the database. A
        // Spell built in memory -- the Open5e importer, every test fixture
        // -- arrives in insertion order. Carry-forward is what makes the
        // order load-bearing: the last row to set a column wins.
        spell.getUpcastRows().stream()
                .filter(row -> row.getLevel() <= level)
                .sorted(Comparator.comparingInt(SpellUpcastRow::getLevel))
                .forEach(row -> apply(row, resolved));

        return resolved;
    }

    private ResolvedUpcastDTO baseOf(Spell spell) {
        ResolvedUpcastDTO base = new ResolvedUpcastDTO();
        base.setTargetCount(spell.getTargetCount());
        base.setDuration(spell.getDuration());
        base.setDurationUnit(spell.getDurationUnit());
        base.setAreaSize(spell.getAreaOfEffectSize());
        base.setConcentration(spell.isConcentration());

        Damage primary = baseDamageOf(spell);
        if (primary != null) {
            base.setDieAmount(primary.getAmount());
            base.setDieType(primary.getDie());
            base.setFlatDamage(primary.getBaseDamage());
            base.setQuantityOfCasts(primary.getCastQuantity());
        }
        return base;
    }

    // The spell's own dice expression is the first damage row carrying a
    // literal value. ABILITY_MODIFIER and PROFICIENCY_BONUS rows are bonus
    // damages resolved per character at read time, not the base
    // expression, and nothing orders them after it: the homebrew API
    // stores SpellRequestDTO.damages in the order the client sent them
    // (SpellManagementService.applyDamages). Taking damages.get(0) blindly
    // would read a leading bonus row as "0 dice of DamageDie.NONE".
    //
    // Returns null when the spell has no dice of its own, so the damage
    // columns stay null rather than picking up a bonus row's placeholder.
    private static Damage baseDamageOf(Spell spell) {
        return spell.getDamages().stream()
                .filter(SpellUpcastResolver::hasLiteralValue)
                .findFirst()
                .orElse(null);
    }

    // valueSource is nullable=false with a FLAT default, so a null here
    // only ever means a freshly built entity that never set it.
    private static boolean hasLiteralValue(Damage damage) {
        return damage.getValueSource() == null || damage.getValueSource() == ValueSource.FLAT;
    }

    // Each non-null column overwrites; each null column is left as it was.
    // Spelled out field by field rather than reflected over, so the
    // "null means unchanged" rule is visible at the point it is enforced.
    private void apply(SpellUpcastRow row, ResolvedUpcastDTO resolved) {
        if (row.getDieAmount() != null) {
            resolved.setDieAmount(row.getDieAmount());
        }
        if (row.getDieType() != null) {
            resolved.setDieType(row.getDieType());
        }
        if (row.getFlatDamage() != null) {
            resolved.setFlatDamage(row.getFlatDamage());
        }
        if (row.getQuantityOfCasts() != null) {
            resolved.setQuantityOfCasts(row.getQuantityOfCasts());
        }
        if (row.getTargetCount() != null) {
            resolved.setTargetCount(row.getTargetCount());
        }
        if (row.getDuration() != null) {
            resolved.setDuration(row.getDuration());
        }
        if (row.getDurationUnit() != null) {
            resolved.setDurationUnit(row.getDurationUnit());
        }
        if (row.getAreaSize() != null) {
            resolved.setAreaSize(row.getAreaSize());
        }
        if (row.getConcentration() != null) {
            resolved.setConcentration(row.getConcentration());
        }
    }
}
