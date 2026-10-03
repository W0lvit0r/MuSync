import { describe, expect, it } from "vitest";
import { makeGrantedSpell, makeSpell, makeSpellbookEntry } from "@/test/spellFixtures";
import { ResolvedUpcast, Spellbook, SpellbookClass } from "@/types/CharacterSheetTypes";
import { SpellDamage } from "@/types/SpellsTypes";
import {
  actionLabel,
  alwaysPreparedGranted,
  applyFilters,
  budgetCounters,
  budgetLabel,
  bucketByLevel,
  canPrepare,
  cantripHeader,
  castingTimeFor,
  chosenHeading,
  duplicatePrepareMessage,
  emptyClassMessage,
  entryKey,
  expandedListSpellIds,
  formatCastingTimeShort,
  formatDamage,
  formatMechanics,
  formatSlotCount,
  grantedByAccessType,
  grantedRowKey,
  isLinkedToClass,
  pactMagicLabel,
  preparedThroughOtherClass,
  resolveSelectedClassId,
  selectionGroups,
  showSpellsButton,
  spellcastingFor,
  SpellFilters,
  spellLevelHeading,
  trailLabel,
} from "./spellsUtils";

function makeClass(overrides: Partial<SpellbookClass> = {}): SpellbookClass {
  return {
    classId: 1,
    className: "Wizard",
    spellcastingAbility: "INT",
    spellcasting: null,
    budget: null,
    preparedCantrips: 0,
    preparedSpells: 0,
    ...overrides,
  };
}

function makeSpellbook(overrides: Partial<Spellbook> = {}): Spellbook {
  return {
    slots: { slotsByLevel: [4, 3, 2, 0, 0, 0, 0, 0, 0], pactSlots: null, pactSlotLevel: null },
    classes: [makeClass()],
    prepared: [],
    available: [],
    caster: true,
    ...overrides,
  };
}

function makeDamage(overrides: Partial<SpellDamage> = {}): SpellDamage {
  return {
    id: null,
    die: "NONE",
    amount: 0,
    baseDamage: null,
    damageType: "FIRE",
    valueSource: "FLAT",
    abilityRef: null,
    castQuantity: null,
    ...overrides,
  };
}

// resolved is populated only for cantrips (R2); this factory gives every
// levelled-spell-irrelevant column its "no value" default so a test only
// has to spell out the columns it actually exercises.
function makeResolved(overrides: Partial<ResolvedUpcast> = {}): ResolvedUpcast {
  return {
    dieAmount: null,
    dieType: null,
    flatDamage: null,
    quantityOfCasts: null,
    targetCount: null,
    duration: null,
    durationUnit: null,
    areaSize: null,
    concentration: null,
    ...overrides,
  };
}

describe("applyFilters", () => {
  const filters = (over: Partial<SpellFilters> = {}): SpellFilters => ({
    name: "",
    level: null,
    castingTime: null,
    school: null,
    ...over,
  });

  it("matches a name case-insensitively on a substring", () => {
    expect(applyFilters([makeSpellbookEntry()], filters({ name: "fire" }))).toHaveLength(1);
    expect(applyFilters([makeSpellbookEntry()], filters({ name: "ice" }))).toHaveLength(0);
  });

  it("combines several filters as AND", () => {
    const f = filters({ name: "fire", level: 3, castingTime: "ACTION", school: "EVOCATION" });
    expect(applyFilters([makeSpellbookEntry()], f)).toHaveLength(1);
    expect(applyFilters([makeSpellbookEntry()], { ...f, level: 4 })).toHaveLength(0);
  });

  it("treats level 0 as a real filter value, not as absent", () => {
    const cantrip = makeSpellbookEntry({ spell: makeSpell({ id: 2, name: "Light", level: 0 }) });
    expect(applyFilters([cantrip, makeSpellbookEntry()], filters({ level: 0 }))).toHaveLength(1);
  });

  it("returns everything when no filter is set", () => {
    expect(applyFilters([makeSpellbookEntry()], filters({ name: "  " }))).toHaveLength(1);
  });
});

describe("bucketByLevel", () => {
  it("groups by level ascending with cantrips first", () => {
    const cantrip = makeSpellbookEntry({ spell: makeSpell({ id: 2, name: "Light", level: 0 }) });
    const buckets = bucketByLevel([makeSpellbookEntry(), cantrip]);

    expect(buckets.map((b) => b.level)).toEqual([0, 3]);
    expect(buckets[0].entries).toHaveLength(1);
  });

  // A filtered-out level must not leave an empty segment behind.
  it("omits levels with no entries", () => {
    expect(bucketByLevel([]).length).toBe(0);
  });

  it("sorts entries within a level by name", () => {
    const banishment = makeSpellbookEntry({ spell: makeSpell({ id: 3, name: "Banishment", level: 3 }) });
    expect(bucketByLevel([makeSpellbookEntry(), banishment])[0].entries.map((e) => e.spell.name)).toEqual([
      "Banishment",
      "Fireball",
    ]);
  });
});

describe("formatDamage", () => {
  it("formats dice with a flat bonus", () => {
    expect(formatDamage(makeResolved({ dieAmount: 8, dieType: "D6", flatDamage: 3 }), [])).toBe("8d6+3");
  });

  it("formats dice with no flat bonus", () => {
    expect(formatDamage(makeResolved({ dieAmount: 8, dieType: "D6" }), [])).toBe("8d6");
  });

  it("formats flat-only damage", () => {
    expect(formatDamage(makeResolved({ dieAmount: 0, dieType: "NONE", flatDamage: 20 }), [])).toBe("20");
  });

  it("shows a cast quantity as a multiplier", () => {
    expect(formatDamage(makeResolved({ dieAmount: 2, dieType: "D6", quantityOfCasts: 3 }), [])).toBe("3 x 2d6");
  });

  // The whole degradation rule in one assertion: no data means no output,
  // never a placeholder.
  it("returns null when there is no damage at all", () => {
    expect(formatDamage(makeResolved(), [])).toBeNull();
  });

  it("appends bonus damage rows by their source", () => {
    const bonus = [makeDamage({ valueSource: "ABILITY_MODIFIER", abilityRef: "CHA" })];
    expect(formatDamage(makeResolved({ dieAmount: 1, dieType: "D10" }), bonus)).toBe("1d10 + CHA");
  });

  // R2 (Critical): `resolved` is populated only for cantrips -- every
  // levelled spell has `resolved: null`, and the brief's tests never
  // exercised that path. Without deriving the base from the spell's own
  // damage rows, every levelled spell would show no damage at all.
  describe("levelled spells (resolved: null)", () => {
    it("derives dice from the first FLAT row", () => {
      const damages = [makeDamage({ die: "D6", amount: 8, valueSource: "FLAT" })];
      expect(formatDamage(null, damages)).toBe("8d6");
    });

    it("combines the FLAT base with an ABILITY_MODIFIER bonus exactly once", () => {
      const damages = [
        makeDamage({ die: "D6", amount: 8, valueSource: "FLAT" }),
        makeDamage({ valueSource: "ABILITY_MODIFIER", abilityRef: "CHA" }),
      ];
      expect(formatDamage(null, damages)).toBe("8d6 + CHA");
    });

    it("falls back to a flat-only FLAT row with die NONE", () => {
      const damages = [makeDamage({ die: "NONE", baseDamage: 20, valueSource: "FLAT" })];
      expect(formatDamage(null, damages)).toBe("20");
    });

    it("renders a PROFICIENCY_BONUS row as '+ PB'", () => {
      const damages = [
        makeDamage({ die: "D10", amount: 1, valueSource: "FLAT" }),
        makeDamage({ valueSource: "PROFICIENCY_BONUS" }),
      ];
      expect(formatDamage(null, damages)).toBe("1d10 + PB");
    });

    it("returns null for a levelled spell with no FLAT row and no bonus", () => {
      expect(formatDamage(null, [])).toBeNull();
    });
  });
});

describe("formatMechanics", () => {
  it("shows a save ability with its DC", () => {
    expect(
      formatMechanics(makeSpell({ attackRoll: false, saveAbility: "DEX" }), {
        saveDC: 15,
        attackBonus: 7,
        calculated: true,
      }),
    ).toEqual(["DEX 15"]);
  });

  it("shows an attack bonus with a sign", () => {
    expect(
      formatMechanics(makeSpell({ attackRoll: true, saveAbility: null }), {
        saveDC: 15,
        attackBonus: 7,
        calculated: true,
      }),
    ).toEqual(["+7"]);
  });

  // Contagion, Ray of Enfeeblement, Plane Shift, Dispel Evil and Good.
  it("shows both for a spell that is attack and save", () => {
    expect(
      formatMechanics(makeSpell({ attackRoll: true, saveAbility: "CON" }), {
        saveDC: 15,
        attackBonus: 7,
        calculated: true,
      }),
    ).toEqual(["+7", "CON 15"]);
  });

  it("shows nothing for a spell with neither", () => {
    expect(
      formatMechanics(makeSpell({ attackRoll: false, saveAbility: null }), {
        saveDC: 15,
        attackBonus: null,
        calculated: true,
      }),
    ).toEqual([]);
  });

  // A character whose sheet gave no DC must show the ability alone rather
  // than "DEX null".
  it("shows the save ability alone when no DC is known", () => {
    expect(
      formatMechanics(makeSpell({ attackRoll: false, saveAbility: "DEX" }), {
        saveDC: null,
        attackBonus: null,
        calculated: true,
      }),
    ).toEqual(["DEX"]);
  });

  // R3: an entry whose class isn't in `book.classes` (A4) has no
  // spellcasting block at all -- not just a missing DC inside one.
  it("shows nothing for the attack bonus when there is no spellcasting block at all", () => {
    expect(formatMechanics(makeSpell({ attackRoll: true, saveAbility: null }), null)).toEqual([]);
  });

  it("shows the save ability alone when there is no spellcasting block at all", () => {
    expect(formatMechanics(makeSpell({ attackRoll: false, saveAbility: "DEX" }), null)).toEqual(["DEX"]);
  });

  // R3: pin the sign for 0 and negative bonuses too.
  it("pins the sign on a zero attack bonus", () => {
    expect(
      formatMechanics(makeSpell({ attackRoll: true, saveAbility: null }), {
        saveDC: null,
        attackBonus: 0,
        calculated: true,
      }),
    ).toEqual(["+0"]);
  });

  it("pins the sign on a negative attack bonus", () => {
    expect(
      formatMechanics(makeSpell({ attackRoll: true, saveAbility: null }), {
        saveDC: null,
        attackBonus: -1,
        calculated: true,
      }),
    ).toEqual(["-1"]);
  });
});

// R4 (A8): `countPrepared` is dropped. Budget counters read
// `SpellbookClass.preparedCantrips`/`preparedSpells` directly -- the
// server's own counts, kept in step by useSpellbook -- so there's no second,
// independently computed number to disagree with them. No tests here.

describe("budgetLabel", () => {
  it("labels a prepared caster's counter", () => {
    expect(budgetLabel({ maxSpells: 9, maxCantrips: 4, prepared: true })).toBe("Prepared");
  });

  // A Sorcerer must never see the word "prepared".
  it("labels a known caster's counter", () => {
    expect(budgetLabel({ maxSpells: 6, maxCantrips: 5, prepared: false })).toBe("Known");
  });
});

// R5: selectionGroups, canPrepare and trailLabel are new pure rules the
// amendments need. What matters most is that no entry is ever dropped or
// duplicated -- a spell vanishing because its class is unrecognised is the
// original D2 bug wearing a different hat (A4).
describe("selectionGroups", () => {
  it("puts an unprepared, listed available entry for the selected class in `listed`", () => {
    const listed = makeSpellbookEntry({ classId: 1, prepared: false, unlisted: false });
    const sb = makeSpellbook({ available: [listed] });

    const groups = selectionGroups(sb, 1);
    expect(groups.listed).toEqual([listed]);
    expect(groups.unlisted).toEqual([]);
  });

  it("gives unlisted entries their own group, separate from listed", () => {
    const unlisted = makeSpellbookEntry({ classId: 1, prepared: false, unlisted: true });
    const sb = makeSpellbook({ available: [unlisted] });

    const groups = selectionGroups(sb, 1);
    expect(groups.unlisted).toEqual([unlisted]);
    expect(groups.listed).toEqual([]);
  });

  it("never shows a prepared spell in `listed` or `unlisted`", () => {
    const prepared = makeSpellbookEntry({ classId: 1, prepared: true, unlisted: false });
    const sb = makeSpellbook({ available: [prepared], prepared: [prepared] });

    const groups = selectionGroups(sb, 1);
    expect(groups.listed).toEqual([]);
    expect(groups.unlisted).toEqual([]);
    expect(groups.prepared).toEqual([prepared]);
  });

  it("keeps a spell held through two classes in each class's own groups separately", () => {
    const wizardEntry = makeSpellbookEntry({ classId: 1, className: "Wizard", prepared: false });
    const clericEntry = makeSpellbookEntry({
      spell: makeSpell({ id: 1, name: "Fireball" }),
      classId: 2,
      className: "Cleric",
      prepared: false,
    });
    const sb = makeSpellbook({
      classes: [makeClass({ classId: 1 }), makeClass({ classId: 2, className: "Cleric" })],
      available: [wizardEntry, clericEntry],
    });

    expect(selectionGroups(sb, 1).listed).toEqual([wizardEntry]);
    expect(selectionGroups(sb, 2).listed).toEqual([clericEntry]);
  });

  it("puts a classId: null entry and an unknown-class entry in `other`, deduplicated, even when present in both source lists", () => {
    const legacyEntry = makeSpellbookEntry({
      spell: makeSpell({ id: 5, name: "Legacy Spell" }),
      classId: null,
      className: null,
      prepared: true,
    });
    const unknownClassEntry = makeSpellbookEntry({
      spell: makeSpell({ id: 6, name: "Unknown Class Spell" }),
      classId: 99,
      className: "Non-Caster",
      prepared: true,
    });
    const sb = makeSpellbook({
      available: [legacyEntry, unknownClassEntry],
      prepared: [legacyEntry, unknownClassEntry],
    });

    const groups = selectionGroups(sb, 1);
    expect(groups.other).toHaveLength(2);
    expect(groups.other.map((e) => e.spell.id).sort()).toEqual([5, 6]);
  });

  // Bug fix: `listed`/`unlisted`/`prepared` match on `entry.classId ===
  // selectedClassId`, but a `classId: null` entry would satisfy that
  // against a `selectedClassId` of `null` (the before-a-class-is-selected
  // state) -- and land in a per-class group AND in `other`, which also
  // collects it because its class is unrecognised. `other` is the only
  // group an unrecognised-class entry belongs to. Covered across all three
  // source states an entry can be in.
  it("with selectedClassId null, a classId: null entry appears only in `other` (unlisted: false)", () => {
    const entry = makeSpellbookEntry({ spell: makeSpell({ id: 10 }), classId: null, unlisted: false, prepared: false });
    const sb = makeSpellbook({ available: [entry] });

    const groups = selectionGroups(sb, null);
    expect(groups.listed).toEqual([]);
    expect(groups.other).toEqual([entry]);
  });

  it("with selectedClassId null, a classId: null entry appears only in `other` (unlisted: true)", () => {
    const entry = makeSpellbookEntry({ spell: makeSpell({ id: 11 }), classId: null, unlisted: true, prepared: false });
    const sb = makeSpellbook({ available: [entry] });

    const groups = selectionGroups(sb, null);
    expect(groups.unlisted).toEqual([]);
    expect(groups.other).toEqual([entry]);
  });

  it("with selectedClassId null, a classId: null prepared entry appears only in `other`", () => {
    const entry = makeSpellbookEntry({ spell: makeSpell({ id: 12 }), classId: null, prepared: true });
    const sb = makeSpellbook({ available: [entry], prepared: [entry] });

    const groups = selectionGroups(sb, null);
    expect(groups.prepared).toEqual([]);
    expect(groups.other).toEqual([entry]);
  });

  // Same bug, the other trigger: `selectedClassId` itself is an id the
  // character doesn't have, and happens to equal an unrecognised entry's
  // own `classId`.
  it("with an unrecognised selectedClassId, an entry carrying that same id appears only in `other`", () => {
    const entry = makeSpellbookEntry({ spell: makeSpell({ id: 13 }), classId: 99, prepared: false });
    const sb = makeSpellbook({ available: [entry] });

    const groups = selectionGroups(sb, 99);
    expect(groups.listed).toEqual([]);
    expect(groups.other).toEqual([entry]);
  });

  // The core guarantee, strengthened from "at least once" to "exactly
  // once": for any selectedClassId -- a valid class, null, or an id the
  // character doesn't have -- every entry belonging to that class plus
  // every unrecognised-class entry appears in exactly one of the four
  // groups. An entry belonging to a *different* valid class correctly
  // appears in none of them: that's A4's one-class-at-a-time view, not a
  // drop, so it's asserted separately.
  describe("exactly-once coverage", () => {
    const classOneListed = makeSpellbookEntry({
      spell: makeSpell({ id: 1, name: "Listed" }),
      classId: 1,
      prepared: false,
      unlisted: false,
    });
    const classOneUnlisted = makeSpellbookEntry({
      spell: makeSpell({ id: 2, name: "Unlisted" }),
      classId: 1,
      prepared: false,
      unlisted: true,
    });
    const classOnePrepared = makeSpellbookEntry({ spell: makeSpell({ id: 3, name: "Prepared" }), classId: 1, prepared: true });
    const classTwoListed = makeSpellbookEntry({
      spell: makeSpell({ id: 4, name: "Other Class" }),
      classId: 2,
      className: "Cleric",
      prepared: false,
    });
    const legacy = makeSpellbookEntry({ spell: makeSpell({ id: 5, name: "Legacy" }), classId: null, prepared: false });
    // classId 99 doubles as the "unrecognised selectedClassId" used below.
    const unknownClass = makeSpellbookEntry({ spell: makeSpell({ id: 6, name: "Homebrew Class" }), classId: 99, prepared: true });

    const sb = makeSpellbook({
      classes: [makeClass({ classId: 1 }), makeClass({ classId: 2, className: "Cleric" })],
      available: [classOneListed, classOneUnlisted, classOnePrepared, classTwoListed, legacy, unknownClass],
      prepared: [classOnePrepared, unknownClass],
    });

    // Keyed by (spell.id, classId) per the rulings, even though this
    // dataset happens to give every spell a unique id -- the two-class
    // case is covered separately above.
    function identityCounts(selectedClassId: number | null): Map<string, number> {
      const groups = selectionGroups(sb, selectedClassId);
      const all = [...groups.listed, ...groups.unlisted, ...groups.prepared, ...groups.other];
      const counts = new Map<string, number>();
      for (const entry of all) {
        const key = `${entry.spell.id}:${entry.classId ?? "null"}`;
        counts.set(key, (counts.get(key) ?? 0) + 1);
      }
      return counts;
    }

    it("for a valid selected class: its entries plus every unrecognised-class entry appear exactly once; the other class's entries appear in none", () => {
      const counts = identityCounts(1);
      expect(counts.get("1:1")).toBe(1);
      expect(counts.get("2:1")).toBe(1);
      expect(counts.get("3:1")).toBe(1);
      expect(counts.get("5:null")).toBe(1);
      expect(counts.get("6:99")).toBe(1);
      expect(counts.get("4:2")).toBeUndefined();
    });

    it("for selectedClassId null: only the unrecognised-class entries appear, exactly once each", () => {
      const counts = identityCounts(null);
      expect(counts.get("5:null")).toBe(1);
      expect(counts.get("6:99")).toBe(1);
      expect(counts.get("1:1")).toBeUndefined();
      expect(counts.get("2:1")).toBeUndefined();
      expect(counts.get("3:1")).toBeUndefined();
      expect(counts.get("4:2")).toBeUndefined();
    });

    it("for an unrecognised selectedClassId: only the unrecognised-class entries appear, exactly once each", () => {
      const counts = identityCounts(99);
      expect(counts.get("5:null")).toBe(1);
      expect(counts.get("6:99")).toBe(1);
      expect(counts.get("1:1")).toBeUndefined();
      expect(counts.get("2:1")).toBeUndefined();
      expect(counts.get("3:1")).toBeUndefined();
      expect(counts.get("4:2")).toBeUndefined();
    });
  });
});

describe("canPrepare", () => {
  it("is true when the entry's classId is one of the character's classes", () => {
    const sb = makeSpellbook({ classes: [makeClass({ classId: 1 })] });
    expect(canPrepare(makeSpellbookEntry({ classId: 1 }), sb)).toBe(true);
  });

  it("is false when the entry has no classId (a legacy row)", () => {
    const sb = makeSpellbook({ classes: [makeClass({ classId: 1 })] });
    expect(canPrepare(makeSpellbookEntry({ classId: null }), sb)).toBe(false);
  });

  it("is false when the entry's classId isn't one of the character's classes", () => {
    const sb = makeSpellbook({ classes: [makeClass({ classId: 1 })] });
    expect(canPrepare(makeSpellbookEntry({ classId: 99 }), sb)).toBe(false);
  });
});

describe("trailLabel", () => {
  const fixedDate = (iso: string) => `on ${iso}`;

  it("is null when the owner made the change", () => {
    expect(trailLabel(makeSpellbookEntry({ changedByNonOwner: false }), fixedDate)).toBeNull();
  });

  it("names the non-owner and the date", () => {
    const entry = makeSpellbookEntry({ changedByNonOwner: true, changedByName: "Alice", changedAt: "2026-09-20T00:00:00Z" });
    expect(trailLabel(entry, fixedDate)).toBe("Changed by Alice · on 2026-09-20T00:00:00Z");
  });

  // Never "Unknown".
  it("falls back to 'someone else' when the name is null", () => {
    const entry = makeSpellbookEntry({ changedByNonOwner: true, changedByName: null, changedAt: "2026-09-20T00:00:00Z" });
    expect(trailLabel(entry, fixedDate)).toBe("Changed by someone else · on 2026-09-20T00:00:00Z");
  });

  it("drops the date entirely when changedAt is null", () => {
    const entry = makeSpellbookEntry({ changedByNonOwner: true, changedByName: "Alice", changedAt: null });
    expect(trailLabel(entry, fixedDate)).toBe("Changed by Alice");
  });

  it("uses a locale date by default", () => {
    const entry = makeSpellbookEntry({ changedByNonOwner: true, changedByName: "Alice", changedAt: "2026-09-20T00:00:00Z" });
    expect(trailLabel(entry)).toMatch(/^Changed by Alice · /);
  });
});

// R3: every CastingTime, not just the brief's three.
describe("formatCastingTimeShort", () => {
  it("abbreviates ACTION as 'A', ignoring the amount", () => {
    expect(formatCastingTimeShort(makeSpell({ castingTime: "ACTION", castingTimeAmount: 1 }))).toBe("A");
  });

  it("abbreviates BONUS_ACTION as 'BA'", () => {
    expect(formatCastingTimeShort(makeSpell({ castingTime: "BONUS_ACTION", castingTimeAmount: 1 }))).toBe("BA");
  });

  it("abbreviates REACTION as 'R'", () => {
    expect(formatCastingTimeShort(makeSpell({ castingTime: "REACTION", castingTimeAmount: 1 }))).toBe("R");
  });

  it("renders MINUTE with its amount", () => {
    expect(formatCastingTimeShort(makeSpell({ castingTime: "MINUTE", castingTimeAmount: 1 }))).toBe("1 min");
    expect(formatCastingTimeShort(makeSpell({ castingTime: "MINUTE", castingTimeAmount: 10 }))).toBe("10 min");
  });

  it("renders HOUR with its amount", () => {
    expect(formatCastingTimeShort(makeSpell({ castingTime: "HOUR", castingTimeAmount: 8 }))).toBe("8 h");
  });
});

// spells-e4 Task 4 (Spell View) rulings ------------------------------------

describe("entryKey", () => {
  it("combines spell id and classId", () => {
    const entry = makeSpellbookEntry({ spell: makeSpell({ id: 7 }), classId: 2 });
    expect(entryKey(entry)).toBe("7:2");
  });

  // R1: a classId of null (a legacy class-less row) still needs a stable,
  // distinct key -- "null" as a literal string, not the JS value.
  it("keys a null classId distinctly from a real one", () => {
    const withClass = makeSpellbookEntry({ spell: makeSpell({ id: 7 }), classId: 2 });
    const withoutClass = makeSpellbookEntry({ spell: makeSpell({ id: 7 }), classId: null });
    expect(entryKey(withoutClass)).toBe("7:null");
    expect(entryKey(withoutClass)).not.toBe(entryKey(withClass));
  });

  // R1: the case the Spell View exists to get right -- the same spell held
  // through two classes must not collide.
  it("gives two rows of the same spell under different classes different keys", () => {
    const first = makeSpellbookEntry({ spell: makeSpell({ id: 9 }), classId: 1 });
    const second = makeSpellbookEntry({ spell: makeSpell({ id: 9 }), classId: 2 });
    expect(entryKey(first)).not.toBe(entryKey(second));
  });
});

describe("spellcastingFor", () => {
  it("returns the spellcasting block of the entry's own class", () => {
    const spellcasting = { saveDC: 15, attackBonus: 7, calculated: true };
    const book = makeSpellbook({ classes: [makeClass({ classId: 1, spellcasting })] });
    const entry = makeSpellbookEntry({ classId: 1 });
    expect(spellcastingFor(entry, book)).toBe(spellcasting);
  });

  // R2: two rows of the same spell under two classes read their OWN class's
  // numbers, not each other's.
  it("gives each of two classes its own spellcasting block", () => {
    const wizard = { saveDC: 15, attackBonus: 7, calculated: true };
    const sorcerer = { saveDC: 13, attackBonus: 5, calculated: true };
    const book = makeSpellbook({
      classes: [
        makeClass({ classId: 1, spellcasting: wizard }),
        makeClass({ classId: 2, spellcasting: sorcerer }),
      ],
    });
    expect(spellcastingFor(makeSpellbookEntry({ classId: 1 }), book)).toBe(wizard);
    expect(spellcastingFor(makeSpellbookEntry({ classId: 2 }), book)).toBe(sorcerer);
  });

  it("returns null for a null classId", () => {
    const book = makeSpellbook();
    expect(spellcastingFor(makeSpellbookEntry({ classId: null }), book)).toBeNull();
  });

  // A4: an entry's classId may not be one of book.classes at all.
  it("returns null for a classId not in book.classes", () => {
    const book = makeSpellbook({ classes: [makeClass({ classId: 1 })] });
    expect(spellcastingFor(makeSpellbookEntry({ classId: 99 }), book)).toBeNull();
  });
});

describe("cantripHeader", () => {
  it("reads a single class's server-counted budget", () => {
    const book = makeSpellbook({
      classes: [makeClass({ preparedCantrips: 3, budget: { maxCantrips: 4, maxSpells: 9, prepared: true } })],
    });
    expect(cantripHeader(book)).toBe("Cantrips · 3 / 4");
  });

  // R3: sums the server's per-class counts, not the rendered rows.
  it("sums across a multiclass character's classes", () => {
    const book = makeSpellbook({
      classes: [
        makeClass({ classId: 1, preparedCantrips: 3, budget: { maxCantrips: 4, maxSpells: 9, prepared: true } }),
        makeClass({ classId: 2, preparedCantrips: 2, budget: { maxCantrips: 2, maxSpells: 6, prepared: false } }),
      ],
    });
    expect(cantripHeader(book)).toBe("Cantrips · 5 / 6");
  });

  it("sums only the classes with a non-null maxCantrips", () => {
    const book = makeSpellbook({
      classes: [
        makeClass({ classId: 1, preparedCantrips: 3, budget: { maxCantrips: 4, maxSpells: 9, prepared: true } }),
        makeClass({ classId: 2, preparedCantrips: 1, budget: null }),
      ],
    });
    expect(cantripHeader(book)).toBe("Cantrips · 4 / 4");
  });

  it("renders the count alone when no class has a budget", () => {
    const book = makeSpellbook({ classes: [makeClass({ preparedCantrips: 2, budget: null })] });
    expect(cantripHeader(book)).toBe("Cantrips · 2");
  });
});

describe("formatSlotCount", () => {
  it("pluralises correctly", () => {
    expect(formatSlotCount(1)).toBe("1 slot");
    expect(formatSlotCount(2)).toBe("2 slots");
    expect(formatSlotCount(0)).toBe("0 slots");
  });
});

describe("spellLevelHeading", () => {
  it("reads 'Cantrips' for level 0", () => {
    expect(spellLevelHeading(0)).toBe("Cantrips");
  });

  it("reads 'Level N' for a levelled spell", () => {
    expect(spellLevelHeading(3)).toBe("Level 3");
  });
});

describe("pactMagicLabel", () => {
  it("returns null when the character has no pact slots", () => {
    expect(pactMagicLabel({ slotsByLevel: [], pactSlots: null, pactSlotLevel: null })).toBeNull();
  });

  it("formats the pool with its slot level", () => {
    expect(pactMagicLabel({ slotsByLevel: [], pactSlots: 2, pactSlotLevel: 3 })).toBe(
      "Pact Magic · 2 slots (Level 3)",
    );
  });

  it("pluralises a single pact slot", () => {
    expect(pactMagicLabel({ slotsByLevel: [], pactSlots: 1, pactSlotLevel: 1 })).toBe("Pact Magic · 1 slot (Level 1)");
  });
});

// --- spells-e4 Task 5 (Selection view) rules ------------------------------------

// R6 / A9: the single definition of "linked to one of the character's classes".
describe("isLinkedToClass", () => {
  it("is true when the entry's classId is one of the character's classes", () => {
    const sb = makeSpellbook({ classes: [makeClass({ classId: 1 })] });
    expect(isLinkedToClass(makeSpellbookEntry({ classId: 1 }), sb)).toBe(true);
  });

  it("is false for a legacy class-less row", () => {
    const sb = makeSpellbook({ classes: [makeClass({ classId: 1 })] });
    expect(isLinkedToClass(makeSpellbookEntry({ classId: null }), sb)).toBe(false);
  });

  it("is false for a classId the character doesn't have", () => {
    const sb = makeSpellbook({ classes: [makeClass({ classId: 1 })] });
    expect(isLinkedToClass(makeSpellbookEntry({ classId: 99 }), sb)).toBe(false);
  });

  // R6: a class with a null spellcasting block is still a class -- this is
  // why the rule isn't `spellcastingFor(...) === null`.
  it("is true for a class whose spellcasting block is null", () => {
    const sb = makeSpellbook({ classes: [makeClass({ classId: 1, spellcasting: null })] });
    expect(isLinkedToClass(makeSpellbookEntry({ classId: 1 }), sb)).toBe(true);
  });

  it("agrees with canPrepare for every case", () => {
    const sb = makeSpellbook({ classes: [makeClass({ classId: 1 })] });
    for (const classId of [1, null, 99]) {
      const entry = makeSpellbookEntry({ classId });
      expect(canPrepare(entry, sb)).toBe(isLinkedToClass(entry, sb));
    }
  });
});

// R3: the counters read the server's per-class counts (A8), and a null
// budget never guesses a number.
describe("budgetCounters", () => {
  it("formats count / max for a normal budget, with the class-kind caption", () => {
    const cls = makeClass({
      preparedCantrips: 3,
      preparedSpells: 6,
      budget: { maxCantrips: 4, maxSpells: 9, prepared: true },
    });
    expect(budgetCounters(cls)).toEqual({
      caption: "Prepared",
      cantrips: { value: "3 / 4", over: false },
      spells: { value: "6 / 9", over: false },
    });
  });

  it("reads '— / —' for both counters and has no caption when the budget is null", () => {
    const cls = makeClass({ preparedCantrips: 2, preparedSpells: 5, budget: null });
    expect(budgetCounters(cls)).toEqual({
      caption: null,
      cantrips: { value: "— / —", over: false },
      spells: { value: "— / —", over: false },
    });
  });

  it("reads '{count} / —' for a counter whose max alone is null", () => {
    const cls = makeClass({
      preparedCantrips: 2,
      preparedSpells: 5,
      budget: { maxCantrips: null, maxSpells: 6, prepared: false },
    });
    const counters = budgetCounters(cls);
    expect(counters.caption).toBe("Known");
    expect(counters.cantrips).toEqual({ value: "2 / —", over: false });
    expect(counters.spells).toEqual({ value: "5 / 6", over: false });
  });

  it("flags a counter whose count exceeds its max, and only that one", () => {
    const cls = makeClass({
      preparedCantrips: 5,
      preparedSpells: 9,
      budget: { maxCantrips: 4, maxSpells: 9, prepared: true },
    });
    const counters = budgetCounters(cls);
    expect(counters.cantrips).toEqual({ value: "5 / 4", over: true });
    // At the max is not over it.
    expect(counters.spells).toEqual({ value: "9 / 9", over: false });
  });
});

// R4: a known caster never sees "prepared" -- not in the right column's
// heading either.
describe("chosenHeading", () => {
  it("is 'Prepared' for a prepared caster", () => {
    expect(chosenHeading({ maxCantrips: 4, maxSpells: 9, prepared: true })).toBe("Prepared");
  });

  it("is 'Known' for a known caster", () => {
    expect(chosenHeading({ maxCantrips: 4, maxSpells: 6, prepared: false })).toBe("Known");
  });

  it("is the neutral 'Chosen spells' when the budget (and so the kind) is unknown", () => {
    expect(chosenHeading(null)).toBe("Chosen spells");
  });
});

// R4: the arrows' accessible names follow the class kind too.
describe("actionLabel", () => {
  const prepared = { maxCantrips: 4, maxSpells: 9, prepared: true };
  const known = { maxCantrips: 4, maxSpells: 6, prepared: false };

  it("says Prepare / Unprepare for a prepared caster", () => {
    expect(actionLabel(prepared, "prepare", "Shield")).toBe("Prepare Shield");
    expect(actionLabel(prepared, "unprepare", "Shield")).toBe("Unprepare Shield");
  });

  it("says Learn / Forget for a known caster", () => {
    expect(actionLabel(known, "prepare", "Shield")).toBe("Learn Shield");
    expect(actionLabel(known, "unprepare", "Shield")).toBe("Forget Shield");
  });

  it("uses neutral Add / Remove when the kind is unknown", () => {
    expect(actionLabel(null, "prepare", "Shield")).toBe("Add Shield");
    expect(actionLabel(null, "unprepare", "Shield")).toBe("Remove Shield");
  });
});

// R5: the duplicate-class check runs against the payload already in memory.
describe("preparedThroughOtherClass", () => {
  const spell = makeSpell({ id: 7, name: "Shield", level: 1 });

  it("returns the entry prepared through a different class", () => {
    const other = makeSpellbookEntry({ spell, classId: 2, className: "Sorcerer", prepared: true });
    const sb = makeSpellbook({ prepared: [other] });
    expect(preparedThroughOtherClass(sb, 7, 1)).toBe(other);
  });

  it("returns null when the only prepared entry is through the same class", () => {
    const same = makeSpellbookEntry({ spell, classId: 1, prepared: true });
    const sb = makeSpellbook({ prepared: [same] });
    expect(preparedThroughOtherClass(sb, 7, 1)).toBeNull();
  });

  it("returns null when the spell isn't prepared at all", () => {
    const unrelated = makeSpellbookEntry({ spell: makeSpell({ id: 8 }), classId: 2, prepared: true });
    const sb = makeSpellbook({ prepared: [unrelated] });
    expect(preparedThroughOtherClass(sb, 7, 1)).toBeNull();
  });

  it("ignores `available` -- only `prepared` counts as held", () => {
    const availableElsewhere = makeSpellbookEntry({ spell, classId: 2, prepared: false });
    const sb = makeSpellbook({ available: [availableElsewhere] });
    expect(preparedThroughOtherClass(sb, 7, 1)).toBeNull();
  });

  it("counts a class-less legacy row as a different class", () => {
    const legacy = makeSpellbookEntry({ spell, classId: null, className: null, prepared: true });
    const sb = makeSpellbook({ prepared: [legacy] });
    expect(preparedThroughOtherClass(sb, 7, 1)).toBe(legacy);
  });
});

// Review F1: the existing holding is described with the neutral "chosen" in
// every case -- never in the other class's own vocabulary, which would put
// "prepared" in front of a Sorcerer. Only the second sentence's verb varies,
// following the SELECTED class.
describe("duplicatePrepareMessage", () => {
  const spell = makeSpell({ id: 7, name: "Shield", level: 1 });
  const wizardBudget = { maxCantrips: 4, maxSpells: 9, prepared: true };
  const sorcererBudget = { maxCantrips: 4, maxSpells: 6, prepared: false };

  it("names the other class and says it spends a second slot (Wizard selected)", () => {
    const other = makeSpellbookEntry({ spell, classId: 2, className: "Sorcerer", prepared: true });
    expect(duplicatePrepareMessage(other, wizardBudget)).toBe(
      "Shield is already chosen through Sorcerer. Preparing it again uses a second slot of your spell budget.",
    );
  });

  it("never says 'prepared' to a known caster, even when the other class is a prepared caster", () => {
    const other = makeSpellbookEntry({ spell, classId: 1, className: "Wizard", prepared: true });
    const message = duplicatePrepareMessage(other, sorcererBudget);
    expect(message).toBe(
      "Shield is already chosen through Wizard. Learning it again uses a second slot of your spell budget.",
    );
    expect(message).not.toMatch(/prepared/i);
  });

  it("says 'without a class link' rather than printing null, and still never 'prepared'", () => {
    const legacy = makeSpellbookEntry({ spell, classId: null, className: null, prepared: true });
    const message = duplicatePrepareMessage(legacy, sorcererBudget);
    expect(message).toBe(
      "Shield is already chosen without a class link. Learning it again uses a second slot of your spell budget.",
    );
    expect(message).not.toMatch(/null|prepared/i);
  });

  it("uses the neutral 'Adding' when the selected class's budget is unknown", () => {
    const other = makeSpellbookEntry({ spell, classId: 1, className: "Wizard", prepared: true });
    expect(duplicatePrepareMessage(other, null)).toBe(
      "Shield is already chosen through Wizard. Adding it again uses a second slot of your spell budget.",
    );
  });
});

// --- spells-e4 Task 6 -------------------------------------------------------------

// Brief/R4: ActionType has FREE_ACTION but CastingTime doesn't, and MINUTE/HOUR
// spells belong to no segment at all -- Free Action opens unfiltered, which is
// the only entry point those spells have.
describe("castingTimeFor", () => {
  it("maps the three combat segments straight through", () => {
    expect(castingTimeFor("ACTION")).toBe("ACTION");
    expect(castingTimeFor("BONUS_ACTION")).toBe("BONUS_ACTION");
    expect(castingTimeFor("REACTION")).toBe("REACTION");
  });

  it("maps Free Action to null (no casting-time filter)", () => {
    expect(castingTimeFor("FREE_ACTION")).toBeNull();
  });
});

// R3: the caster flag is the server's; while it's unknown, loading hides the
// buttons and an error shows them (so the player can reach Retry).
describe("showSpellsButton", () => {
  it("hides the button while loading", () => {
    expect(showSpellsButton(true, null, null)).toBe(false);
  });

  it("hides the button for a loaded non-caster", () => {
    expect(showSpellsButton(false, null, makeSpellbook({ caster: false }))).toBe(false);
  });

  it("shows the button for a loaded caster", () => {
    expect(showSpellsButton(false, null, makeSpellbook({ caster: true }))).toBe(true);
  });

  it("shows the button on error, even with no spellbook, so the error and Retry are reachable", () => {
    expect(showSpellsButton(false, "Failed to load spellbook.", null)).toBe(true);
  });

  // I1: the Tiefling-Barbarian/Magic-Initiate scenario -- no class
  // spellcasting (caster: false) but a species/feat grant still means there
  // are spells to reach on the sheet.
  it("shows the button for a non-caster with at least one granted row", () => {
    const granted = [makeGrantedSpell({ accessType: "LIMITED" })];
    expect(showSpellsButton(false, null, makeSpellbook({ caster: false, granted }))).toBe(true);
  });

  it("hides the button for a non-caster with no granted rows at all", () => {
    expect(showSpellsButton(false, null, makeSpellbook({ caster: false, granted: [] }))).toBe(false);
  });
});

// R6: default to the first class; after a (re)load, an id that's no longer one
// of the character's classes resets to the first, or null.
describe("resolveSelectedClassId", () => {
  const wizard = makeClass({ classId: 1, className: "Wizard" });
  const cleric = makeClass({ classId: 2, className: "Cleric" });

  it("defaults to the first class when nothing is selected", () => {
    expect(resolveSelectedClassId(makeSpellbook({ classes: [wizard, cleric] }), null)).toBe(1);
  });

  it("keeps a selection that is still one of the classes", () => {
    expect(resolveSelectedClassId(makeSpellbook({ classes: [wizard, cleric] }), 2)).toBe(2);
  });

  it("resets a selection that is no longer one of the classes to the first class", () => {
    expect(resolveSelectedClassId(makeSpellbook({ classes: [cleric] }), 1)).toBe(2);
  });

  it("is null when the character has no classes", () => {
    expect(resolveSelectedClassId(makeSpellbook({ classes: [] }), 1)).toBeNull();
    expect(resolveSelectedClassId(makeSpellbook({ classes: [] }), null)).toBeNull();
  });

  it("keeps the current value while the spellbook hasn't loaded", () => {
    expect(resolveSelectedClassId(null, 3)).toBe(3);
    expect(resolveSelectedClassId(null, null)).toBeNull();
  });
});

// R7: names the class, and only fires when the class has nothing at all --
// checked against the unfiltered payload, never the filtered rows.
describe("emptyClassMessage", () => {
  const wizard = makeClass({ classId: 1, className: "Wizard" });

  it("names the class when it has no entries on any list", () => {
    expect(emptyClassMessage(makeSpellbook({ classes: [wizard] }), 1)).toBe(
      "Your DM hasn't put any Wizard spells on a spell list yet.",
    );
  });

  it("is null when the class has a listed entry", () => {
    const listed = makeSpellbookEntry({ classId: 1 });
    expect(emptyClassMessage(makeSpellbook({ classes: [wizard], available: [listed] }), 1)).toBeNull();
  });

  it("is null when the class only has an unlisted entry", () => {
    const unlisted = makeSpellbookEntry({ classId: 1, unlisted: true });
    expect(emptyClassMessage(makeSpellbook({ classes: [wizard], available: [unlisted] }), 1)).toBeNull();
  });

  // selectionGroups' listed/unlisted exclude prepared entries (A1), so a class
  // whose every spell is already prepared has empty listed/unlisted groups --
  // but the DM clearly did author spells for it.
  it("is null when every one of the class's spells is already prepared", () => {
    const held = makeSpellbookEntry({ classId: 1, prepared: true });
    expect(
      emptyClassMessage(makeSpellbook({ classes: [wizard], available: [held], prepared: [held] }), 1),
    ).toBeNull();
  });

  it("ignores another class's entries and the not-linked group", () => {
    const cleric = makeClass({ classId: 2, className: "Cleric" });
    const clericSpell = makeSpellbookEntry({ classId: 2, className: "Cleric" });
    const legacy = makeSpellbookEntry({ classId: null, className: null, prepared: true });
    const spellbook = makeSpellbook({
      classes: [wizard, cleric],
      available: [clericSpell, legacy],
      prepared: [legacy],
    });
    expect(emptyClassMessage(spellbook, 1)).toBe("Your DM hasn't put any Wizard spells on a spell list yet.");
  });

  it("is null when no class is selected", () => {
    expect(emptyClassMessage(makeSpellbook({ classes: [] }), null)).toBeNull();
  });
});

// --- Granted spells (E2 sheet-parity Task 9) --------------------------------

describe("granted spells", () => {
  const alwaysPrepared = makeGrantedSpell({ spellEffectId: 1, accessType: "ALWAYS_PREPARED", spellId: 10 });
  const expandedList = makeGrantedSpell({ spellEffectId: 2, accessType: "EXPANDED_LIST", spellId: 20 });
  const limited = makeGrantedSpell({ spellEffectId: 3, accessType: "LIMITED", spellId: 30 });
  const permanent = makeGrantedSpell({ spellEffectId: 4, accessType: "PERMANENT", spellId: 40 });

  describe("grantedByAccessType", () => {
    it("filters granted rows by their accessType", () => {
      const spellbook = makeSpellbook({ granted: [alwaysPrepared, expandedList, limited, permanent] });
      expect(grantedByAccessType(spellbook, "LIMITED")).toEqual([limited]);
      expect(grantedByAccessType(spellbook, "ALWAYS_PREPARED")).toEqual([alwaysPrepared]);
    });

    it("treats a missing granted array the same as an empty one", () => {
      const spellbook = makeSpellbook();
      expect(grantedByAccessType(spellbook, "LIMITED")).toEqual([]);
    });
  });

  it("alwaysPreparedGranted returns only ALWAYS_PREPARED rows", () => {
    const spellbook = makeSpellbook({ granted: [alwaysPrepared, expandedList, limited] });
    expect(alwaysPreparedGranted(spellbook)).toEqual([alwaysPrepared]);
  });

  it("expandedListSpellIds returns the spellIds of every EXPANDED_LIST grant", () => {
    const secondExpanded = makeGrantedSpell({ spellEffectId: 5, accessType: "EXPANDED_LIST", spellId: 21 });
    const spellbook = makeSpellbook({ granted: [alwaysPrepared, expandedList, secondExpanded, limited] });
    expect(expandedListSpellIds(spellbook)).toEqual(new Set([20, 21]));
  });

  it("expandedListSpellIds is empty when there are no EXPANDED_LIST grants", () => {
    expect(expandedListSpellIds(makeSpellbook({ granted: [limited] }))).toEqual(new Set());
  });

  describe("grantedRowKey", () => {
    it("keys by spellEffectId when characterFeatId is null", () => {
      expect(grantedRowKey(makeGrantedSpell({ spellEffectId: 7, characterFeatId: null }))).toBe("effect-7:");
    });

    it("keys a picked row by its pick, in a key space of its own", () => {
      expect(grantedRowKey(makeGrantedSpell({ spellEffectId: null, characterPickId: 7 }))).toBe("pick-7");
      expect(grantedRowKey(makeGrantedSpell({ spellEffectId: null, characterFeatPickId: 7, characterFeatId: 2 }))).toBe(
        "featpick-7",
      );
    });

    it("keeps two copies of a repeatable feat's grant apart by characterFeatId", () => {
      const first = grantedRowKey(makeGrantedSpell({ spellEffectId: 7, characterFeatId: 1 }));
      const second = grantedRowKey(makeGrantedSpell({ spellEffectId: 7, characterFeatId: 2 }));
      expect(first).not.toBe(second);
    });
  });
});
