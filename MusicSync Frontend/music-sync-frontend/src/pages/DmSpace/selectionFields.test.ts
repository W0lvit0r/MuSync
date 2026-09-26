import { describe, it, expect } from "vitest";
import { FeatureDTO } from "@/types/ClassesTypes";
import {
  SelectionFieldsValue,
  defaultSelectionFields,
  selectionFieldsOf,
  selectionRequestFields,
  selectionSummary,
  validateSelection,
} from "./selectionFields";

describe("selectionRequestFields", () => {
  it("sends only the chosen type's fields, in feat mode", () => {
    const v: SelectionFieldsValue = { ...defaultSelectionFields(), abilities: ["STR"], spellLevel: 3, spellClassId: 4 };
    expect(selectionRequestFields(v, true)).toEqual({ selectionType: "OPTIONS" });
    expect(selectionRequestFields({ ...v, selectionType: "ABILITY" }, true)).toEqual({
      selectionType: "ABILITY", abilities: ["STR"], abilityPurpose: "SCORE_INCREASE", allowRepeat: false,
    });
    expect(selectionRequestFields({ ...v, selectionType: "SPELLS" }, true)).toEqual({
      selectionType: "SPELLS", spellLevel: 3, spellClassId: 4,
    });
  });

  it("omits spellClassId for a non-feat SPELLS Selection (E1 ruling)", () => {
    const v: SelectionFieldsValue = { ...defaultSelectionFields(), selectionType: "SPELLS", spellLevel: 3, spellClassId: 4 };
    expect(selectionRequestFields(v, false)).toEqual({ selectionType: "SPELLS", spellLevel: 3 });
  });

  it("sends a PROFICIENCY Selection's category and no ability/spell keys", () => {
    const v: SelectionFieldsValue = {
      ...defaultSelectionFields(),
      selectionType: "PROFICIENCY",
      proficiencyCategory: "SKILL",
      abilities: ["STR"],
      spellLevel: 3,
      spellClassId: 4,
    };
    expect(selectionRequestFields(v, false)).toEqual({ selectionType: "PROFICIENCY", proficiencyCategory: "SKILL" });
  });

  it("sends a FEAT Selection bare", () => {
    const v: SelectionFieldsValue = {
      ...defaultSelectionFields(),
      selectionType: "FEAT",
      abilities: ["STR"],
      spellLevel: 3,
      spellClassId: 4,
      proficiencyCategory: "SKILL",
    };
    expect(selectionRequestFields(v, false)).toEqual({ selectionType: "FEAT" });
  });
});

describe("validateSelection", () => {
  it("checks an ability set against the picks (D7, D8)", () => {
    const v: SelectionFieldsValue = { ...defaultSelectionFields(), selectionType: "ABILITY" };
    expect(validateSelection(v, 1)).toBe("Pick at least one ability.");
    expect(validateSelection({ ...v, abilities: ["STR", "CON"] }, 3)).toBe(
      "Picks can't exceed the 2 allowed abilities unless the same ability may be picked twice.",
    );
    expect(validateSelection({ ...v, abilities: ["STR", "CON"], allowRepeat: true }, 3)).toBeNull();
  });

  it("bounds an allowRepeat ABILITY selection at 2x the allowed abilities (controller ruling 1)", () => {
    const v: SelectionFieldsValue = {
      ...defaultSelectionFields(),
      selectionType: "ABILITY",
      abilities: ["STR", "CON"],
      allowRepeat: true,
    };
    // 2 allowed abilities * 2 = 4: exactly 2x is accepted.
    expect(validateSelection(v, 4)).toBeNull();
    // 2x + 1 is rejected.
    expect(validateSelection(v, 5)).toBe(
      "Picks can't exceed twice the 2 allowed abilities (4) even with repeats allowed.",
    );
  });

  it("rejects a non-integer pick count", () => {
    expect(validateSelection(defaultSelectionFields(), 1.5)).toBe("Picks must be a whole number.");
  });

  it("checks the spell level", () => {
    const v: SelectionFieldsValue = { ...defaultSelectionFields(), selectionType: "SPELLS" };
    expect(validateSelection({ ...v, spellLevel: 10 }, 1)).toBe("The spell level must be between 0 and 9.");
    expect(validateSelection({ ...v, spellLevel: 0 }, 2)).toBeNull();
  });

  it("requires a category for a PROFICIENCY Selection", () => {
    const v: SelectionFieldsValue = { ...defaultSelectionFields(), selectionType: "PROFICIENCY" };
    expect(validateSelection(v, 1)).toBe("a Proficiency Selection needs a proficiencyCategory");
    expect(validateSelection({ ...v, proficiencyCategory: "SKILL" }, 1)).toBeNull();
  });
});

describe("selectionFieldsOf", () => {
  it("reads a feature's fields, defaulting the missing ones", () => {
    const feature = {
      id: 1, kind: "CHOICE", name: "Level 1 Spell", level: 1, description: "x", maxUses: null, regainAt: null,
      actions: [], passives: [], options: [], pickCounts: [{ level: 1, picks: 1 }],
      selectionType: "SPELLS", spellLevel: 1, spellClassId: 4,
    } as FeatureDTO;
    expect(selectionFieldsOf(feature)).toEqual({
      selectionType: "SPELLS", abilities: [], abilityPurpose: "SCORE_INCREASE", allowRepeat: false,
      spellLevel: 1, spellClassId: 4, proficiencyCategory: null,
    });
  });

  it("reads a PROFICIENCY feature's category", () => {
    const feature = {
      id: 1, kind: "CHOICE", name: "Tool", level: 1, description: "x", maxUses: null, regainAt: null,
      actions: [], passives: [], options: [], pickCounts: [{ level: 1, picks: 1 }],
      selectionType: "PROFICIENCY", proficiencyCategory: "TOOL",
    } as FeatureDTO;
    expect(selectionFieldsOf(feature)).toEqual({
      selectionType: "PROFICIENCY", abilities: [], abilityPurpose: "SCORE_INCREASE", allowRepeat: false,
      spellLevel: 0, spellClassId: null, proficiencyCategory: "TOOL",
    });
  });
});

describe("selectionSummary", () => {
  function choice(overrides: Partial<FeatureDTO>): FeatureDTO {
    return {
      id: 1, kind: "CHOICE", name: "x", level: 1, description: "x", maxUses: null, regainAt: null,
      actions: [], passives: [], options: [], pickCounts: [{ level: 1, picks: 1 }], ...overrides,
    };
  }
  const CLASSES = [{ id: 4, name: "Wizard" }];

  it("describes each type", () => {
    expect(selectionSummary(choice({}), CLASSES)).toBe("Pick 1 option");
    expect(
      selectionSummary(
        choice({
          pickCounts: [{ level: 1, picks: 2 }], selectionType: "ABILITY", abilities: ["STR", "CON"],
          abilityPurpose: "SCORE_INCREASE", allowRepeat: true,
        }),
        CLASSES,
      ),
    ).toBe("Pick 2 of STR, CON · Score increase · the same ability may be picked twice");
    expect(
      selectionSummary(
        choice({ pickCounts: [{ level: 1, picks: 2 }], selectionType: "SPELLS", spellLevel: 0, spellClassId: 4 }),
        CLASSES,
      ),
    ).toBe("Pick 2 cantrips from Wizard");
    expect(
      selectionSummary(choice({ selectionType: "SPELLS", spellLevel: 1, spellClassId: null }), CLASSES),
    ).toBe("Pick 1 level-1 spell from any class");
    expect(
      selectionSummary(
        choice({ pickCounts: [{ level: 1, picks: 2 }], selectionType: "PROFICIENCY", proficiencyCategory: "SKILL" }),
        CLASSES,
      ),
    ).toBe("Pick 2 proficiencies · Skill");
    expect(selectionSummary(choice({ selectionType: "FEAT" }), CLASSES)).toBe("Pick 1 feat");
  });
});
