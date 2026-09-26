import { describe, it, expect } from "vitest";
import {
  filterSkillsByPanel,
  proficiencyFillFraction,
  proficiencyFillColor,
} from "./skillPanelsUtils";
import { CharacterSkillDTO } from "@/types/CharacterSheetTypes";

function skill(overrides: Partial<CharacterSkillDTO> = {}): CharacterSkillDTO {
  return {
    id: 1,
    skillDefinitionId: 1,
    skillName: "Stealth",
    mainAbility: "DEX",
    modifier: { value: -2, modifications: [] },
    governingAbility: "DEX",
    proficiency: "NONE",
    disadvantage: false,
    views: [],
    ...overrides,
  };
}

describe("filterSkillsByPanel", () => {
  it("includes a skill whose views contains the selected panel", () => {
    const skills = [skill({ skillName: "Stealth", views: ["COMBAT", "EXPLORATION"] })];
    expect(filterSkillsByPanel(skills, "COMBAT").map((s) => s.skillName)).toEqual([
      "Stealth",
    ]);
  });

  it("excludes a skill whose views does not contain the selected panel", () => {
    const skills = [skill({ skillName: "Deception", views: ["SOCIAL"] })];
    expect(filterSkillsByPanel(skills, "COMBAT")).toEqual([]);
  });

  it("excludes a custom skill with an empty views array from every panel", () => {
    const skills = [skill({ skillName: "Ki-Energy (WIS)", views: [] })];
    expect(filterSkillsByPanel(skills, "COMBAT")).toEqual([]);
    expect(filterSkillsByPanel(skills, "EXPLORATION")).toEqual([]);
    expect(filterSkillsByPanel(skills, "SOCIAL")).toEqual([]);
  });

  it("includes a multi-panel skill in each of its panels", () => {
    const skills = [skill({ skillName: "Medicine", views: ["COMBAT", "EXPLORATION", "SOCIAL"] })];
    expect(filterSkillsByPanel(skills, "SOCIAL").map((s) => s.skillName)).toEqual([
      "Medicine",
    ]);
  });
});

describe("proficiencyFillFraction", () => {
  it("returns 0 for NONE", () => {
    expect(proficiencyFillFraction("NONE")).toBe(0);
  });

  it("returns 0.5 for HALF", () => {
    expect(proficiencyFillFraction("HALF")).toBe(0.5);
  });

  it("returns 1 for FULL", () => {
    expect(proficiencyFillFraction("FULL")).toBe(1);
  });

  it("returns 1 for EXPERTISE", () => {
    expect(proficiencyFillFraction("EXPERTISE")).toBe(1);
  });
});

describe("proficiencyFillColor", () => {
  it("returns blue for FULL", () => {
    expect(proficiencyFillColor("FULL")).toBe("#3B82F6");
  });

  it("returns blue for HALF", () => {
    expect(proficiencyFillColor("HALF")).toBe("#3B82F6");
  });

  it("returns yellow for EXPERTISE", () => {
    expect(proficiencyFillColor("EXPERTISE")).toBe("#EAB308");
  });
});
