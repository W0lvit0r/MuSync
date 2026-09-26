import { describe, it, expect } from "vitest";
import {
  emptyPrerequisite,
  proficiencyChoices,
  toPrerequisiteRequest,
  validatePrerequisites,
} from "./featPrerequisites";

describe("toPrerequisiteRequest", () => {
  it("keeps only the fields the type uses", () => {
    expect(
      toPrerequisiteRequest({ ...emptyPrerequisite("MIN_ABILITY"), abilities: ["STR", "DEX"], value: 13, text: "stale" }),
    ).toEqual({
      type: "MIN_ABILITY", value: 13, abilities: ["STR", "DEX"], proficiencyCategory: null,
      proficiencyValue: null, requiredFeatId: null, text: null,
    });
    expect(toPrerequisiteRequest({ ...emptyPrerequisite("TEXT"), text: "  Elf or half-elf  ", value: 4 })).toEqual({
      type: "TEXT", value: null, abilities: [], proficiencyCategory: null,
      proficiencyValue: null, requiredFeatId: null, text: "Elf or half-elf",
    });
  });

  it("never sends the response-only requiredFeatName back", () => {
    const request = toPrerequisiteRequest({
      ...emptyPrerequisite("FEAT"), requiredFeatId: 2, requiredFeatName: "Grappler (Nox)",
    });
    expect(request).toEqual({
      type: "FEAT", value: null, abilities: [], proficiencyCategory: null,
      proficiencyValue: null, requiredFeatId: 2, text: null,
    });
    expect(request).not.toHaveProperty("requiredFeatName");
  });
});

describe("validatePrerequisites", () => {
  it("accepts one valid row of every type", () => {
    expect(
      validatePrerequisites([
        emptyPrerequisite("MIN_LEVEL"),
        { ...emptyPrerequisite("MIN_ABILITY"), abilities: ["STR"] },
        emptyPrerequisite("SPELLCASTING"),
        { ...emptyPrerequisite("PROFICIENCY"), proficiencyValue: "HEAVY_ARMOR" },
        { ...emptyPrerequisite("FEAT"), requiredFeatId: 2 },
        { ...emptyPrerequisite("TEXT"), text: "Elf" },
      ]),
    ).toBeNull();
  });

  it("names the first broken row", () => {
    expect(validatePrerequisites([emptyPrerequisite("SPELLCASTING"), emptyPrerequisite("MIN_ABILITY")])).toBe(
      "Prerequisite 2: pick at least one ability.",
    );
    expect(validatePrerequisites([{ ...emptyPrerequisite("MIN_LEVEL"), value: 21 }])).toBe(
      "Prerequisite 1: the level must be between 1 and 20.",
    );
    expect(validatePrerequisites([{ ...emptyPrerequisite("MIN_ABILITY"), abilities: ["STR"], value: null }])).toBe(
      "Prerequisite 1: the score must be between 1 and 30.",
    );
    expect(validatePrerequisites([emptyPrerequisite("PROFICIENCY")])).toBe("Prerequisite 1: pick a proficiency.");
    expect(validatePrerequisites([emptyPrerequisite("FEAT")])).toBe("Prerequisite 1: pick a feat.");
    expect(validatePrerequisites([emptyPrerequisite("TEXT")])).toBe("Prerequisite 1: the text is required.");
  });
});

describe("proficiencyChoices", () => {
  it("lists a category's constants sorted by their label", () => {
    const labels = {
      armorProficiencies: { SHIELDS: "Shields", HEAVY_ARMOR: "Heavy Armor" },
      weaponProficiencies: {},
      toolProficiencies: {},
      languages: {},
    };
    expect(proficiencyChoices("ARMOR", labels)).toEqual([
      { value: "HEAVY_ARMOR", label: "Heavy Armor" },
      { value: "SHIELDS", label: "Shields" },
    ]);
    expect(proficiencyChoices("TOOL", null)).toEqual([]);
  });
});
