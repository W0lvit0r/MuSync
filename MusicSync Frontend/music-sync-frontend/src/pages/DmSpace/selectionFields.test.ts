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

  it("spellRequestSendsTheClassOnEveryRoot", () => {
    const v: SelectionFieldsValue = { ...defaultSelectionFields(), selectionType: "SPELLS", spellLevel: 3, spellClassId: 4 };
    expect(selectionRequestFields(v, false)).toEqual({ selectionType: "SPELLS", spellLevel: 3, spellClassId: 4 });
    expect(selectionRequestFields({ ...v, spellClassId: null }, false, true)).toEqual({
      selectionType: "SPELLS", spellLevel: 3, spellClassId: null,
    });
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
      allowedValues: [], allowedSkillIds: [], proficiencyLevel: "FULL", classScope: "ANY", requiresProficiency: false,
      secondProficiencyCategory: null, grantsSavingThrow: false,
      ritualOnly: false, attackRollOnly: false, spellAccess: "ALWAYS", spellUses: 1, spellRegainAt: "LONG_REST",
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
      allowedValues: [], allowedSkillIds: [], proficiencyLevel: "FULL", classScope: "ANY", requiresProficiency: false,
      secondProficiencyCategory: null, grantsSavingThrow: false,
      ritualOnly: false, attackRollOnly: false, spellAccess: "ALWAYS", spellUses: 1, spellRegainAt: "LONG_REST",
    });
  });

  it("readsTheSpellSettingsWithDefaults", () => {
    const choice = (o: Partial<FeatureDTO>) =>
      ({
        id: 1, kind: "CHOICE", name: "x", level: 1, description: "x", maxUses: null, regainAt: null,
        actions: [], passives: [], options: [], pickCounts: [{ level: 1, picks: 1 }],
        selectionType: "SPELLS", spellLevel: 1, ...o,
      }) as FeatureDTO;
    expect(selectionFieldsOf(choice({ spellAccess: null, spellUses: null, spellRegainAt: null }))).toMatchObject({
      ritualOnly: false, attackRollOnly: false, spellAccess: "ALWAYS", spellUses: 1, spellRegainAt: "LONG_REST",
    });
    expect(
      selectionFieldsOf(
        choice({ ritualOnly: true, attackRollOnly: true, spellAccess: "LIMITED", spellUses: 3, spellRegainAt: "SHORT_REST" }),
      ),
    ).toMatchObject({
      ritualOnly: true, attackRollOnly: true, spellAccess: "LIMITED", spellUses: 3, spellRegainAt: "SHORT_REST",
    });
  });
});

describe("spell choice settings", () => {
  const SPELLS: SelectionFieldsValue = {
    ...defaultSelectionFields(), selectionType: "SPELLS", spellLevel: 1, spellClassId: 4,
  };
  const choice = (o: Partial<FeatureDTO>): FeatureDTO => ({
    id: 1, kind: "CHOICE", name: "x", level: 1, description: "x", maxUses: null, regainAt: null,
    actions: [], passives: [], options: [], pickCounts: [{ level: 1, picks: 1 }],
    selectionType: "SPELLS", spellLevel: 1, ...o,
  });

  it("limitedSendsUsesAndRest", () => {
    const v = {
      ...SPELLS, ritualOnly: true, spellAccess: "LIMITED" as const, spellUses: 2, spellRegainAt: "SHORT_REST" as const,
    };
    expect(selectionRequestFields(v, false)).toEqual({
      selectionType: "SPELLS", spellLevel: 1, spellClassId: 4, ritualOnly: true,
      spellAccess: "LIMITED", spellUses: 2, spellRegainAt: "SHORT_REST",
    });
    expect(selectionRequestFields({ ...SPELLS, spellAccess: "AT_WILL", spellUses: 2 }, true)).toEqual({
      selectionType: "SPELLS", spellLevel: 1, spellClassId: 4, spellAccess: "AT_WILL",
    });
  });

  it("alwaysSendsNoAccessFields", () => {
    const sent = selectionRequestFields({ ...SPELLS, spellUses: 5, spellRegainAt: "SHORT_REST" }, false);
    expect(sent).toEqual({ selectionType: "SPELLS", spellLevel: 1, spellClassId: 4 });
    for (const key of ["spellAccess", "spellUses", "spellRegainAt", "ritualOnly", "attackRollOnly"]) {
      expect(sent).not.toHaveProperty(key);
    }
  });

  it("sendsTheAttackRollFilterOnlyForCantrips", () => {
    const v = { ...SPELLS, attackRollOnly: true };
    expect(selectionRequestFields(v, false)).not.toHaveProperty("attackRollOnly");
    expect(selectionRequestFields({ ...v, spellLevel: 0 }, false)).toHaveProperty("attackRollOnly", true);
  });

  it("limitedNeedsAtLeastOneUse", () => {
    const v = { ...SPELLS, spellAccess: "LIMITED" as const };
    const message = "a limited Spells Selection needs spellUses of at least 1 and a spellRegainAt";
    expect(validateSelection({ ...v, spellUses: 0 }, 1)).toBe(message);
    expect(validateSelection({ ...v, spellUses: 1.5 }, 1)).toBe(message);
    expect(validateSelection({ ...v, spellUses: 1 }, 1)).toBeNull();
    expect(validateSelection({ ...SPELLS, spellUses: 0 }, 1)).toBeNull();
  });

  it("summaryNamesRestrictionsAndAvailability", () => {
    const classes = [{ id: 4, name: "Wizard" }];
    expect(selectionSummary(choice({ spellClassId: 4, ritualOnly: true }), classes)).toBe(
      "Pick 1 level-1 spell from Wizard · rituals only",
    );
    expect(selectionSummary(choice({ spellLevel: 0, attackRollOnly: true, spellAccess: "AT_WILL" }), classes)).toBe(
      "Pick 1 cantrip from any class · attack-roll cantrips · at will",
    );
    expect(
      selectionSummary(choice({ spellAccess: "LIMITED", spellUses: 2, spellRegainAt: "SHORT_REST" }), classes),
    ).toBe("Pick 1 level-1 spell from any class · 2/short rest");
    expect(
      selectionSummary(choice({ spellAccess: "LIMITED", spellUses: 1, spellRegainAt: "LONG_REST" }), classes),
    ).toBe("Pick 1 level-1 spell from any class · 1/long rest");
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

const PROFICIENCY: SelectionFieldsValue = {
  ...defaultSelectionFields(),
  selectionType: "PROFICIENCY",
  proficiencyCategory: "SKILL",
};

describe("proficiency choice fields", () => {
  it("readsTheNewFieldsWithDefaults", () => {
    const base = {
      id: 1, kind: "CHOICE", name: "x", level: 1, description: "x", maxUses: null, regainAt: null,
      actions: [], passives: [], options: [], pickCounts: [{ level: 1, picks: 1 }],
      selectionType: "PROFICIENCY", proficiencyCategory: "SKILL",
    } as FeatureDTO;
    expect(defaultSelectionFields()).toMatchObject({
      allowedValues: [], allowedSkillIds: [], proficiencyLevel: "FULL", classScope: "ANY", requiresProficiency: false,
    });
    expect(
      selectionFieldsOf({
        ...base, allowedSkillIds: [3, 5], proficiencyLevel: null, classScope: "MULTICLASS", requiresProficiency: true,
      }),
    ).toMatchObject({
      allowedSkillIds: [3, 5], allowedValues: [], proficiencyLevel: "FULL", classScope: "MULTICLASS",
      requiresProficiency: true,
    });
    expect(selectionFieldsOf({ ...base, allowedValues: ["A"], proficiencyLevel: "EXPERTISE", classScope: null })).toMatchObject({
      allowedValues: ["A"], proficiencyLevel: "EXPERTISE", classScope: "ANY",
    });
  });

  it("skillRequestSendsSkillIdsAndExpertise", () => {
    const v = {
      ...PROFICIENCY, allowedSkillIds: [3, 5], allowedValues: ["X"], proficiencyLevel: "EXPERTISE" as const,
      requiresProficiency: true,
    };
    expect(selectionRequestFields(v, false)).toEqual({
      selectionType: "PROFICIENCY", proficiencyCategory: "SKILL", allowedSkillIds: [3, 5],
      proficiencyLevel: "EXPERTISE", requiresProficiency: true,
    });
    // Proficiency level sends neither the level nor the precondition.
    expect(selectionRequestFields({ ...v, proficiencyLevel: "FULL" }, false)).toEqual({
      selectionType: "PROFICIENCY", proficiencyCategory: "SKILL", allowedSkillIds: [3, 5],
    });
  });

  it("toolRequestSendsValuesOnly", () => {
    const v = {
      ...PROFICIENCY, proficiencyCategory: "TOOL" as const, allowedValues: ["SMITHS_TOOLS"], allowedSkillIds: [3],
      proficiencyLevel: "EXPERTISE" as const, requiresProficiency: true,
    };
    expect(selectionRequestFields(v, false)).toEqual({
      selectionType: "PROFICIENCY", proficiencyCategory: "TOOL", allowedValues: ["SMITHS_TOOLS"],
    });
  });

  it("scopeIsSentOnlyForClassFeatures", () => {
    const v = { ...PROFICIENCY, classScope: "FIRST_CLASS" as const };
    expect(selectionRequestFields(v, false)).not.toHaveProperty("classScope");
    expect(selectionRequestFields(v, false, true)).toHaveProperty("classScope", "FIRST_CLASS");
    expect(selectionRequestFields({ ...v, classScope: "ANY" }, false, true)).not.toHaveProperty("classScope");
  });

  it("emptyListsAreOmitted", () => {
    expect(selectionRequestFields(PROFICIENCY, false)).toEqual({
      selectionType: "PROFICIENCY", proficiencyCategory: "SKILL",
    });
    expect(selectionRequestFields({ ...PROFICIENCY, proficiencyCategory: "LANGUAGE" }, false)).toEqual({
      selectionType: "PROFICIENCY", proficiencyCategory: "LANGUAGE",
    });
  });

  it("otherTypesSendNoneOfThem", () => {
    const v = {
      ...PROFICIENCY, allowedValues: ["A"], allowedSkillIds: [3], proficiencyLevel: "EXPERTISE" as const,
      classScope: "MULTICLASS" as const, requiresProficiency: true,
    };
    for (const selectionType of ["OPTIONS", "ABILITY", "SPELLS", "FEAT"] as const) {
      const sent = selectionRequestFields({ ...v, selectionType }, true, true);
      for (const key of ["allowedValues", "allowedSkillIds", "proficiencyLevel", "classScope", "requiresProficiency"]) {
        expect(sent).not.toHaveProperty(key);
      }
    }
  });

  it("picksAboveTheAllowedListAreRejected", () => {
    const v = { ...PROFICIENCY, allowedSkillIds: [3, 5] };
    expect(validateSelection(v, 2)).toBeNull();
    expect(validateSelection(v, 3)).toBe("picks can't exceed the number of allowed values");
    const tools = { ...PROFICIENCY, proficiencyCategory: "TOOL" as const, allowedValues: ["A"] };
    expect(validateSelection(tools, 2)).toBe("picks can't exceed the number of allowed values");
    expect(validateSelection(PROFICIENCY, 9)).toBeNull();
  });

  it("summaryNamesExpertiseScopeAndCount", () => {
    const choice = (o: Partial<FeatureDTO>) =>
      ({
        id: 1, kind: "CHOICE", name: "x", level: 1, description: "x", maxUses: null, regainAt: null,
        actions: [], passives: [], options: [], pickCounts: [{ level: 1, picks: 2 }],
        selectionType: "PROFICIENCY", proficiencyCategory: "SKILL", ...o,
      }) as FeatureDTO;
    expect(
      selectionSummary(
        choice({ proficiencyLevel: "EXPERTISE", classScope: "FIRST_CLASS", allowedSkillIds: [1, 2, 3, 4] }),
        [],
      ),
    ).toBe("Pick 2 proficiencies · Skill · Expertise · first class · 4 allowed");
    expect(selectionSummary(choice({ classScope: "MULTICLASS", proficiencyCategory: "TOOL", allowedValues: ["A"] }), [])).toBe(
      "Pick 2 proficiencies · Tool · multiclass · 1 allowed",
    );
  });
});

describe("second category and saving-throw grant", () => {
  const base = {
    id: 1, kind: "CHOICE", name: "x", level: 1, description: "x", maxUses: null, regainAt: null,
    actions: [], passives: [], options: [], pickCounts: [{ level: 1, picks: 1 }],
  };

  it("readsTheTwoNewFields", () => {
    expect(defaultSelectionFields()).toMatchObject({ secondProficiencyCategory: null, grantsSavingThrow: false });
    expect(
      selectionFieldsOf({
        ...base, selectionType: "PROFICIENCY", proficiencyCategory: "SKILL", secondProficiencyCategory: "TOOL",
      } as FeatureDTO),
    ).toMatchObject({ secondProficiencyCategory: "TOOL", grantsSavingThrow: false });
    expect(
      selectionFieldsOf({
        ...base, selectionType: "ABILITY", abilities: ["CON"], grantsSavingThrow: true,
      } as FeatureDTO),
    ).toMatchObject({ secondProficiencyCategory: null, grantsSavingThrow: true });
  });

  it("twoCategoryRequestSendsNoListFields", () => {
    const v: SelectionFieldsValue = {
      ...PROFICIENCY, secondProficiencyCategory: "TOOL", allowedSkillIds: [3], allowedValues: ["A"],
      proficiencyLevel: "EXPERTISE", requiresProficiency: true, classScope: "FIRST_CLASS",
    };
    expect(selectionRequestFields(v, true)).toEqual({
      selectionType: "PROFICIENCY", proficiencyCategory: "SKILL", secondProficiencyCategory: "TOOL",
    });
    expect(selectionRequestFields({ ...v, secondProficiencyCategory: null }, true)).not.toHaveProperty(
      "secondProficiencyCategory",
    );
  });

  // B2b final review: both properties are feat-only (the server 400s them elsewhere).
  it("secondCategoryIsSentInFeatModeOnly", () => {
    const v: SelectionFieldsValue = { ...PROFICIENCY, secondProficiencyCategory: "TOOL", allowedSkillIds: [3] };
    expect(selectionRequestFields(v, false, true)).toEqual({
      selectionType: "PROFICIENCY", proficiencyCategory: "SKILL", allowedSkillIds: [3],
    });
  });

  it("savingThrowIsSentInFeatModeOnly", () => {
    const v: SelectionFieldsValue = {
      ...defaultSelectionFields(), selectionType: "ABILITY", abilities: ["CON"], grantsSavingThrow: true,
    };
    expect(selectionRequestFields(v, false)).not.toHaveProperty("grantsSavingThrow");
  });

  it("savingThrowOnlyWithScoreIncrease", () => {
    const v: SelectionFieldsValue = {
      ...defaultSelectionFields(), selectionType: "ABILITY", abilities: ["CON"], grantsSavingThrow: true,
    };
    expect(selectionRequestFields(v, true)).toEqual({
      selectionType: "ABILITY", abilities: ["CON"], abilityPurpose: "SCORE_INCREASE", allowRepeat: false,
      grantsSavingThrow: true,
    });
    expect(selectionRequestFields({ ...v, grantsSavingThrow: false }, true)).not.toHaveProperty("grantsSavingThrow");
    expect(selectionRequestFields({ ...v, abilityPurpose: "SPELLCASTING" }, true)).not.toHaveProperty(
      "grantsSavingThrow",
    );
  });

  it("summaryNamesBoth", () => {
    const summary = (o: Partial<FeatureDTO>) => selectionSummary({ ...base, ...o } as FeatureDTO, []);
    expect(
      summary({ selectionType: "PROFICIENCY", proficiencyCategory: "SKILL", secondProficiencyCategory: "TOOL" }),
    ).toBe("Pick 1 proficiency · Skill or Tool");
    expect(
      summary({
        selectionType: "ABILITY", abilities: ["CON"], abilityPurpose: "SCORE_INCREASE", grantsSavingThrow: true,
      }),
    ).toBe("Pick 1 of CON · Score increase · grants the saving throw");
  });
});
