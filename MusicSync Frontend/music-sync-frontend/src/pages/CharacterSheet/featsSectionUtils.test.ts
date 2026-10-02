import { describe, it, expect } from "vitest";
import { featDisplayName, featPicksText } from "./featsSectionUtils";

describe("featPicksText", () => {
  it("joins a Selection's picks with commas and Selections with dots (spec example)", () => {
    expect(
      featPicksText([
        { selectionId: 20, selectionName: "Spell List", value: "Wizard", valueType: "OPTION" },
        { selectionId: 40, selectionName: "Cantrips", value: "Fire Bolt", valueType: "SPELL" },
        { selectionId: 40, selectionName: "Cantrips", value: "Light", valueType: "SPELL" },
        { selectionId: 41, selectionName: "Level 1 Spell", value: "Magic Missile", valueType: "SPELL" },
        { selectionId: 42, selectionName: "Spellcasting Ability", value: "INT", valueType: "ABILITY" },
      ]),
    ).toBe("Wizard · Fire Bolt, Light · Magic Missile · INT");
  });

  it("renders every MISSING row as a missing pick, in its Selection's group", () => {
    expect(
      featPicksText([
        { selectionId: 40, selectionName: "Cantrips", value: "Fire Bolt", valueType: "SPELL" },
        { selectionId: 40, selectionName: "Cantrips", value: null, valueType: "MISSING" },
        { selectionId: 42, selectionName: "Spellcasting Ability", value: null, valueType: "MISSING" },
      ]),
    ).toBe("Fire Bolt, — (pick missing) · — (pick missing)");
  });

  // B2b: a feat's proficiency picks (Skilled) arrive as display names.
  it("prints PROFICIENCY rows as sent", () => {
    expect(
      featPicksText([
        { selectionId: 50, selectionName: "Proficiencies", value: "Arcana", valueType: "PROFICIENCY" },
        { selectionId: 50, selectionName: "Proficiencies", value: "Thieves' Tools", valueType: "PROFICIENCY" },
      ]),
    ).toBe("Arcana, Thieves' Tools");
  });

  it("groups by selection id, not by name", () => {
    // Two different Selections may share a name (e.g. under two options).
    expect(
      featPicksText([
        { selectionId: 40, selectionName: "Cantrips", value: "Fire Bolt", valueType: "SPELL" },
        { selectionId: 60, selectionName: "Cantrips", value: "Guidance", valueType: "SPELL" },
      ]),
    ).toBe("Fire Bolt · Guidance");
  });
});

describe("featDisplayName", () => {
  it("prefers the linked feat's current name (D21) and falls back to the PDF name", () => {
    expect(
      featDisplayName({ id: 1, featName: "Tough", featId: 10, linkedFeatName: "Tough (Nox)", linked: true, picks: [] }),
    ).toBe("Tough (Nox)");
    expect(
      featDisplayName({ id: 2, featName: "Halfling Origin", featId: null, linkedFeatName: null, linked: false, picks: [] }),
    ).toBe("Halfling Origin");
  });
});
