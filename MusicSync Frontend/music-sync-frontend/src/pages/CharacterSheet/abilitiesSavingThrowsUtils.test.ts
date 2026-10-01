import { describe, it, expect } from "vitest";
import {
  abilityModifier,
  buildMulticlassLine,
  formatModifier,
} from "./abilitiesSavingThrowsUtils";
import { ClassDTO } from "@/types/CharacterSheetTypes";

function classEntry(overrides: Partial<ClassDTO> = {}): ClassDTO {
  return {
    id: 1,
    classId: 4,
    className: "Cleric",
    hitDie: "D8",
    level: 5,
    firstClass: false, spellcasting: [],
    ...overrides,
  };
}

describe("abilityModifier", () => {
  it("computes floor(score / 2) - 5 for an even score", () => {
    expect(abilityModifier(18)).toBe(4);
  });

  it("computes floor(score / 2) - 5 for an odd score, flooring down", () => {
    expect(abilityModifier(15)).toBe(2);
  });

  it("returns a negative modifier for a low score", () => {
    expect(abilityModifier(7)).toBe(-2);
  });

  it("returns zero for a score of 10", () => {
    expect(abilityModifier(10)).toBe(0);
  });
});

describe("buildMulticlassLine", () => {
  it("renders a single class as 'ClassName level'", () => {
    expect(buildMulticlassLine([classEntry({ className: "Cleric", level: 5 })])).toBe(
      "Cleric 5",
    );
  });

  it("joins multiple classes with ' / '", () => {
    expect(
      buildMulticlassLine([
        classEntry({ className: "Cleric", level: 5 }),
        classEntry({ className: "Warlock", level: 5 }),
      ]),
    ).toBe("Cleric 5 / Warlock 5");
  });

  it("renders an unmatched (null) class name as 'Unknown'", () => {
    expect(
      buildMulticlassLine([
        classEntry({ className: null, level: 5 }),
        classEntry({ className: "Warlock", level: 5 }),
      ]),
    ).toBe("Unknown 5 / Warlock 5");
  });

  it("returns an empty string for no classes", () => {
    expect(buildMulticlassLine([])).toBe("");
  });
});

describe("formatModifier", () => {
  it("prefixes a positive modifier with '+'", () => {
    expect(formatModifier(4)).toBe("+4");
  });

  it("prefixes zero with '+'", () => {
    expect(formatModifier(0)).toBe("+0");
  });

  it("leaves a negative modifier's own '-' sign as-is", () => {
    expect(formatModifier(-2)).toBe("-2");
  });
});
