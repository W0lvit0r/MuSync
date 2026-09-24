import { describe, it, expect } from "vitest";
import { FeatureDTO } from "@/types/ClassesTypes";
import {
  SelectionFieldsValue,
  defaultSelectionFields,
  selectionFieldsOf,
  selectionRequestFields,
  validateSelection,
} from "./selectionFields";

describe("selectionRequestFields", () => {
  it("sends only the chosen type's fields", () => {
    const v: SelectionFieldsValue = { ...defaultSelectionFields(), abilities: ["STR"], spellLevel: 3, spellClassId: 4 };
    expect(selectionRequestFields(v)).toEqual({ selectionType: "OPTIONS" });
    expect(selectionRequestFields({ ...v, selectionType: "ABILITY" })).toEqual({
      selectionType: "ABILITY", abilities: ["STR"], abilityPurpose: "SCORE_INCREASE", allowRepeat: false,
    });
    expect(selectionRequestFields({ ...v, selectionType: "SPELLS" })).toEqual({
      selectionType: "SPELLS", spellLevel: 3, spellClassId: 4,
    });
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

  it("checks the spell level", () => {
    const v: SelectionFieldsValue = { ...defaultSelectionFields(), selectionType: "SPELLS" };
    expect(validateSelection({ ...v, spellLevel: 10 }, 1)).toBe("The spell level must be between 0 and 9.");
    expect(validateSelection({ ...v, spellLevel: 0 }, 2)).toBeNull();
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
      spellLevel: 1, spellClassId: 4,
    });
  });
});
