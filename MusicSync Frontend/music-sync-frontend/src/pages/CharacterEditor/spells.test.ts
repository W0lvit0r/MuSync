import { describe, it, expect } from "vitest";
import { spellFits, spellsById, spellsFor } from "./spells";
import { buildCatalogSpell, buildChoice, buildSpells, SPELL_CLASSES, SPELLS } from "@/test/characterEditorFixtures";
import type { FeatureDTO } from "@/types/ClassesTypes";

const { wizard, cleric } = SPELL_CLASSES;

function spellChoice(level: number | null, classId: number | null, overrides: Partial<FeatureDTO> = {}): FeatureDTO {
  return buildChoice(1, "Spells", 1, "SPELLS", { 1: 1 }, { spellLevel: level, spellClassId: classId, ...overrides });
}

// Mirrors the server's SpellChoiceRulesTest, test for test. The member spell
// list stands in for the server's lookups: its classIds already hold the
// seeded lists and the campaign's DM lists (P2).
describe("spellFits", () => {
  it("levelMustMatch", () => {
    const cantrip = buildCatalogSpell({ id: 1, name: "Fire Bolt" });
    const first = buildCatalogSpell({ id: 2, name: "Magic Missile", level: 1 });

    expect(spellFits(spellChoice(0, null), cantrip)).toBe(true);
    expect(spellFits(spellChoice(0, null), first)).toBe(false);
    expect(spellFits(spellChoice(1, null), first)).toBe(true);
    // A choice without a level takes nothing.
    expect(spellFits(spellChoice(null, null), cantrip)).toBe(false);
    expect(spellFits(buildChoice(1, "Spells", 1, "SPELLS", { 1: 1 }), cantrip)).toBe(false);
  });

  it("classListIsChecked", () => {
    const fireBolt = buildCatalogSpell({ id: 1, name: "Fire Bolt", classIds: [wizard] });
    // On the Cleric's list through a DM list of the campaign.
    const homebrew = buildCatalogSpell({ id: 2, name: "Frost Bolt", homebrew: true, classIds: [cleric] });

    expect(spellFits(spellChoice(0, wizard), fireBolt)).toBe(true);
    expect(spellFits(spellChoice(0, cleric), fireBolt)).toBe(false);
    expect(spellFits(spellChoice(0, cleric), homebrew)).toBe(true);
    expect(spellFits(spellChoice(0, wizard), homebrew)).toBe(false);
    // No class: any spell of the level.
    expect(spellFits(spellChoice(0, null), fireBolt)).toBe(true);
    expect(spellFits(spellChoice(0, null), homebrew)).toBe(true);
    // A spell on no list fits only a choice without a class.
    const listless = buildCatalogSpell({ id: 3, name: "Odd Bolt", classIds: undefined as unknown as number[] });
    expect(spellFits(spellChoice(0, wizard), listless)).toBe(false);
    expect(spellFits(spellChoice(0, null), listless)).toBe(true);
  });

  it("ritualOnly", () => {
    const ritual = buildCatalogSpell({ id: 1, name: "Detect Magic", level: 1, ritual: true });
    const plain = buildCatalogSpell({ id: 2, name: "Magic Missile", level: 1 });
    const choice = spellChoice(1, null, { ritualOnly: true });

    expect(spellFits(choice, ritual)).toBe(true);
    expect(spellFits(choice, plain)).toBe(false);
  });

  it("attackRollOnly", () => {
    const attack = buildCatalogSpell({ id: 1, name: "Fire Bolt", attackRoll: true });
    const plain = buildCatalogSpell({ id: 2, name: "Guidance" });
    const choice = spellChoice(0, null, { attackRollOnly: true });

    expect(spellFits(choice, attack)).toBe(true);
    expect(spellFits(choice, plain)).toBe(false);
  });
});

describe("spellsById", () => {
  // The member spell list holds the global spells and the campaign's own
  // homebrew; another campaign's spell is never in it.
  it("otherCampaignsHomebrewIsNotVisible", () => {
    const known = spellsById(buildSpells());

    expect(known?.has(SPELLS.fireBolt)).toBe(true);
    expect(known?.has(SPELLS.frostBolt)).toBe(true);
    expect(known?.has(SPELLS.foreign)).toBe(false);
    expect(known?.has(999_999)).toBe(false);
  });

  it("is null while the list is not loaded", () => {
    expect(spellsById(null)).toBeNull();
    expect(spellsById(undefined)).toBeNull();
  });
});

describe("spellsFor", () => {
  it("spellsForSortsByName", () => {
    const names = (choice: FeatureDTO) => spellsFor(choice, buildSpells()).map((spell) => spell.name);

    expect(names(spellChoice(0, null))).toEqual(["Eldritch Blast", "Fire Bolt", "Frost Bolt", "Guidance"]);
    expect(names(spellChoice(1, wizard))).toEqual(["Detect Magic", "Magic Missile"]);
    expect(names(spellChoice(0, cleric))).toEqual(["Frost Bolt", "Guidance"]);
    expect(names(spellChoice(2, null))).toEqual([]);

    const unsorted = [
      buildCatalogSpell({ id: 2, name: "light" }),
      buildCatalogSpell({ id: 1, name: "Mending" }),
      buildCatalogSpell({ id: 3, name: "Acid Splash" }),
    ];
    expect(spellsFor(spellChoice(0, null), unsorted).map((spell) => spell.name))
      .toEqual(["Acid Splash", "light", "Mending"]);
    expect(unsorted.map((spell) => spell.id)).toEqual([2, 1, 3]);
  });
});
