package org.wolvitor.CharacterSheet.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.dtos.CharacterSheet.SpellSlotsDTO;
import org.wolvitor.enums.CasterProgression;

import java.util.ArrayList;
import java.util.List;

// Derives spell slots from a character's class levels.
//
// The tables below are rules, not content, so they live here as constants
// rather than in a seeded table -- they change only when the game does.
@Service
@RequiredArgsConstructor
public class SpellSlotCalculator {

    private final CasterProgressionResolver progressionResolver;

    private static final int MAX_SPELL_LEVEL = 9;
    private static final int MAX_TABLE_LEVEL = 20;

    // Multiclass spellcaster slots, PHB p.165 -- identical to the shared
    // full-caster progression on the bard/cleric/druid/sorcerer/wizard
    // class tables. Index 0 is caster level 1.
    private static final int[][] MULTICLASS_SLOTS = {
            {2, 0, 0, 0, 0, 0, 0, 0, 0},
            {3, 0, 0, 0, 0, 0, 0, 0, 0},
            {4, 2, 0, 0, 0, 0, 0, 0, 0},
            {4, 3, 0, 0, 0, 0, 0, 0, 0},
            {4, 3, 2, 0, 0, 0, 0, 0, 0},
            {4, 3, 3, 0, 0, 0, 0, 0, 0},
            {4, 3, 3, 1, 0, 0, 0, 0, 0},
            {4, 3, 3, 2, 0, 0, 0, 0, 0},
            {4, 3, 3, 3, 1, 0, 0, 0, 0},
            {4, 3, 3, 3, 2, 0, 0, 0, 0},
            {4, 3, 3, 3, 2, 1, 0, 0, 0},
            {4, 3, 3, 3, 2, 1, 0, 0, 0},
            {4, 3, 3, 3, 2, 1, 1, 0, 0},
            {4, 3, 3, 3, 2, 1, 1, 0, 0},
            {4, 3, 3, 3, 2, 1, 1, 1, 0},
            {4, 3, 3, 3, 2, 1, 1, 1, 0},
            {4, 3, 3, 3, 2, 1, 1, 1, 1},
            {4, 3, 3, 3, 3, 1, 1, 1, 1},
            {4, 3, 3, 3, 3, 2, 1, 1, 1},
            {4, 3, 3, 3, 3, 2, 2, 1, 1},
    };

    // Pact Magic, PHB p.107. Index 0 is warlock level 1.
    private static final int[] PACT_SLOT_COUNT = {
            1, 2, 2, 2, 2, 2, 2, 2, 2, 2, 3, 3, 3, 3, 3, 3, 4, 4, 4, 4};
    private static final int[] PACT_SLOT_LEVEL = {
            1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5};

    public SpellSlotsDTO calculate(List<Class> classEntries) {
        // Entries feeding the shared pool, and the warlock levels feeding
        // Pact Magic, are collected separately: the two pools never mix.
        //
        // An entry whose level the PDF import could not parse is dropped
        // here rather than contributing zero, so that an unreadable row
        // cannot flip a sibling class onto the multiclass rounding and
        // silently cost it a caster level. That is a product decision about
        // unreadable data, not a rule derived from the PHB: for a real
        // "Paladin 5 / Ranger ?" the honest answer is unknowable, and
        // ignoring what we cannot read is the more defensible default.
        //
        // Warlock levels are SUMMED rather than last-one-wins, deliberately:
        // a messy import can produce two warlock rows for one character, and
        // two rows of the same Pact Magic class are that character's warlock
        // level between them, not a reason for one row to silently vanish.
        List<Class> sharedPoolCasters = new ArrayList<>();
        Integer warlockLevel = null;

        for (Class entry : classEntries) {
            CasterProgression progression = progressionResolver.resolve(entry);
            Integer level = entry.getLevel();
            if (progression == CasterProgression.NONE || level == null || level < 1) {
                continue;
            }
            if (progression == CasterProgression.PACT) {
                warlockLevel = (warlockLevel == null ? 0 : warlockLevel) + level;
                continue;
            }
            sharedPoolCasters.add(entry);
        }

        // PHB p.164: "Once you have the Spellcasting feature from more than
        // one class, use the rules below. If you multiclass but have the
        // Spellcasting feature from only one class, you follow the rules as
        // described in that class."
        //
        // The warlock is deliberately absent from this count. Its feature
        // is Pact Magic, not Spellcasting, and the multiclass sum on p.165
        // does not list warlock levels at all -- so a Paladin 5 / Warlock 5
        // has only ONE Spellcasting class and still reads the Paladin
        // table (caster 3), where a Paladin 5 / Ranger 5 reads the
        // multiclass one (caster 4). The set that triggers the multiclass
        // rounding and the set that feeds the sum are therefore the same
        // set, which is why this is one list and not two.
        boolean multiclass = sharedPoolCasters.size() > 1;

        int casterLevel = 0;
        for (Class entry : sharedPoolCasters) {
            casterLevel += effectiveCasterLevel(
                    progressionResolver.resolve(entry), entry.getLevel(), multiclass);
        }

        return new SpellSlotsDTO(
                sharedSlots(casterLevel),
                warlockLevel == null ? null : PACT_SLOT_COUNT[pactIndex(warlockLevel)],
                warlockLevel == null ? null : PACT_SLOT_LEVEL[pactIndex(warlockLevel)]);
    }

    // The highest spell level one class casts at a class level (character
    // creation B3b, P2): the pact slot level for Pact Magic, otherwise the
    // highest slot level its own class table has a slot for. Always the
    // SINGLE-class rounding -- which spells a class may choose follows its own
    // table, whatever the character multiclasses into. 0 for a non-caster and
    // below level 1; a level beyond 20 answers as level 20.
    public int maxSpellLevel(CasterProgression progression, int classLevel) {
        if (progression == null || classLevel < 1) {
            return 0;
        }
        int level = Math.min(classLevel, MAX_TABLE_LEVEL);
        if (progression == CasterProgression.PACT) {
            return PACT_SLOT_LEVEL[pactIndex(level)];
        }
        int[] slots = sharedSlots(effectiveCasterLevel(progression, level, false));
        for (int spellLevel = MAX_SPELL_LEVEL; spellLevel >= 1; spellLevel--) {
            if (slots[spellLevel - 1] > 0) {
                return spellLevel;
            }
        }
        return 0;
    }

    private static int[] sharedSlots(int casterLevel) {
        if (casterLevel < 1) {
            return new int[MAX_SPELL_LEVEL];
        }
        // Clamped rather than bounds-checked: an imported sheet can carry
        // any level, and the table simply stops climbing after 20.
        return MULTICLASS_SLOTS[Math.min(casterLevel, MAX_TABLE_LEVEL) - 1].clone();
    }

    private static int pactIndex(int warlockLevel) {
        return Math.min(warlockLevel, MAX_TABLE_LEVEL) - 1;
    }

    // The single-class and multiclass rules genuinely differ, and this is
    // not a simplification to tidy away:
    //
    //   A single-class Paladin 5 has 4x1st and 2x2nd -- the PHB Paladin
    //   table, which matches a full caster of level 3, i.e. ceil(5/2).
    //   But the MULTICLASS rule says "add half your levels in paladin,
    //   rounded down", i.e. floor(5/2) = 2. A Paladin 5 / Ranger 5 is
    //   therefore caster level 4, not 6.
    //
    //   The level-1 exception exists because ceil(1/2) = 1 would give a
    //   Paladin 1 two first-level slots, and a Paladin 1 has none. The
    //   Artificer (HALF_UP) has no such exception -- an Artificer 1 does
    //   get slots, and Tasha's has it round UP in the multiclass sum too
    //   -- which is why it is a separate progression.
    //
    //   THIRD mirrors HALF one step further out: an Eldritch Knight's
    //   table matches ceil(level/3), but it earns nothing before fighter
    //   3, where ceil would already have given it a caster level.
    private int effectiveCasterLevel(CasterProgression progression, int level, boolean multiclass) {
        return switch (progression) {
            case FULL -> level;
            case HALF -> multiclass
                    ? Math.floorDiv(level, 2)
                    : (level == 1 ? 0 : ceilDiv(level, 2));
            case HALF_UP -> ceilDiv(level, 2);
            case THIRD -> multiclass
                    ? Math.floorDiv(level, 3)
                    : (level < 3 ? 0 : ceilDiv(level, 3));
            case PACT, NONE -> 0;
        };
    }

    // Hand-rolled: Math.ceilDiv arrived in Java 18 and this project
    // targets 17 (see the root pom's java.version). Both arguments are
    // always positive here, so the +divisor-1 form is safe.
    private static int ceilDiv(int dividend, int divisor) {
        return (dividend + divisor - 1) / divisor;
    }
}
