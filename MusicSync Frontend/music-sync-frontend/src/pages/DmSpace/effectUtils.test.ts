import { describe, it, expect } from "vitest";
import {
  defaultEffectFormState,
  effectToFormState,
  formStateToRequest,
  summarizeEffect,
  validateEffectForm,
  buildEffectLookups,
} from "./effectUtils";
import {
  ConditionEffectDTO,
  ModificationEffectDTO,
  ProficiencyEffectDTO,
  SpellEffectDTO,
} from "@/types/ClassesTypes";

function modification(overrides: Partial<ModificationEffectDTO>): ModificationEffectDTO {
  return {
    id: 200, effectType: "MODIFICATION", targetType: "ADJUSTABLE_VALUE",
    adjustableValue: "ARMOR_CLASS", skillDefinitionId: null, savingThrowAbility: null,
    speedType: null, senseType: null, type: "SET_BASE", valueSource: "FLAT",
    flatValue: 10, sourceAbility: null, label: "Unarmored Defense", ...overrides,
  };
}

const lookups = {
  skillName: (id: number) => (id === 3 ? "Acrobatics" : undefined),
  spellName: (id: number) => (id === 42 ? "Fireball" : undefined),
  proficiencyLabel: (_category: string, value: string) =>
    ({ HEAVY_ARMOR: "Heavy Armor", ELVISH: "Elvish" })[value] ?? value,
};

function proficiency(overrides: Partial<ProficiencyEffectDTO>): ProficiencyEffectDTO {
  return {
    id: 300, effectType: "PROFICIENCY", category: "ARMOR", value: "HEAVY_ARMOR",
    skillDefinitionId: null, level: null, firstClassOnly: false, ...overrides,
  };
}

describe("summarizeEffect", () => {
  it("summarizes a flat SET_BASE modification", () => {
    expect(summarizeEffect(modification({}), lookups)).toBe(
      "SET_BASE ARMOR_CLASS = 10 · Unarmored Defense",
    );
  });

  it("summarizes an ability-modifier BONUS", () => {
    const effect = modification({
      type: "BONUS", valueSource: "ABILITY_MODIFIER", flatValue: null,
      sourceAbility: "DEX", label: "Unarmored Defense (DEX)",
    });
    expect(summarizeEffect(effect, lookups)).toBe(
      "BONUS ARMOR_CLASS + DEX modifier · Unarmored Defense (DEX)",
    );
  });

  it("names skill, saving throw, speed and sense targets", () => {
    const base = { adjustableValue: null, type: "BONUS" as const, valueSource: "PROFICIENCY_BONUS" as const, flatValue: null };
    expect(
      summarizeEffect(modification({ ...base, targetType: "SKILL", skillDefinitionId: 3, label: "L" }), lookups),
    ).toBe("BONUS Acrobatics + proficiency bonus · L");
    expect(
      summarizeEffect(modification({ ...base, targetType: "SKILL", skillDefinitionId: 99, label: "L" }), lookups),
    ).toBe("BONUS Skill #99 + proficiency bonus · L");
    expect(
      summarizeEffect(modification({ ...base, targetType: "SAVING_THROW", savingThrowAbility: "CON", label: "L" }), lookups),
    ).toBe("BONUS CON saving throw + proficiency bonus · L");
    expect(
      summarizeEffect(modification({ ...base, targetType: "SPEED", speedType: "WALKING", label: "L" }), lookups),
    ).toBe("BONUS WALKING speed + proficiency bonus · L");
    expect(
      summarizeEffect(
        modification({ targetType: "SENSE", adjustableValue: null, senseType: "DARKVISION", flatValue: 60, label: "L" }),
        lookups,
      ),
    ).toBe("SET_BASE DARKVISION = 60 · L");
  });

  it("renders a negative flat bonus with a minus sign", () => {
    expect(
      summarizeEffect(modification({ type: "BONUS", flatValue: -2, label: "Curse" }), lookups),
    ).toBe("BONUS ARMOR_CLASS - 2 · Curse");
  });

  it("summarizes each condition mode", () => {
    const effect = (mode: ConditionEffectDTO["mode"]): ConditionEffectDTO => ({
      id: 1, effectType: "CONDITION", condition: "POISONED", mode,
    });
    expect(summarizeEffect(effect("APPLY"), lookups)).toBe("Applies POISONED");
    expect(summarizeEffect(effect("IMMUNE"), lookups)).toBe("Immune to POISONED");
    expect(summarizeEffect(effect("ADVANTAGE_AGAINST"), lookups)).toBe(
      "Advantage against POISONED",
    );
  });

  it("summarizes permanent, always prepared, expanded list, and limited spells using labels", () => {
    const spell = (overrides: Partial<SpellEffectDTO>): SpellEffectDTO => ({
      id: 1, effectType: "SPELL", spellId: 42, accessType: "PERMANENT",
      maxUses: null, regainAt: null, ...overrides,
    });
    expect(summarizeEffect(spell({}), lookups)).toBe("Fireball — permanent");
    expect(summarizeEffect(spell({ accessType: "ALWAYS_PREPARED" }), lookups)).toBe("Fireball — always prepared");
    expect(summarizeEffect(spell({ accessType: "EXPANDED_LIST" }), lookups)).toBe("Fireball — expanded list");
    expect(
      summarizeEffect(spell({ accessType: "LIMITED", maxUses: 1, regainAt: "LONG_REST" }), lookups),
    ).toBe("Fireball — 1× / LONG_REST");
    expect(summarizeEffect(spell({ spellId: 7 }), lookups)).toBe("Spell #7 — permanent");
  });
});

describe("formStateToRequest", () => {
  it("sends only the slot matching the target type and only the field the value source needs", () => {
    const state = {
      ...defaultEffectFormState(),
      targetType: "SAVING_THROW" as const,
      savingThrowAbility: "WIS" as const,
      adjustableValue: "ARMOR_CLASS" as const,
      skillDefinitionId: 3,
      type: "BONUS" as const,
      valueSource: "ABILITY_MODIFIER" as const,
      sourceAbility: "CHA" as const,
      flatValue: 5,
      label: "  Aura  ",
      spellId: 42,
    };
    expect(formStateToRequest(state)).toEqual({
      effectType: "MODIFICATION",
      targetType: "SAVING_THROW",
      savingThrowAbility: "WIS",
      type: "BONUS",
      valueSource: "ABILITY_MODIFIER",
      sourceAbility: "CHA",
      label: "Aura",
    });
  });

  it("omits both flatValue and sourceAbility for PROFICIENCY_BONUS", () => {
    const state = {
      ...defaultEffectFormState(),
      targetType: "SKILL" as const,
      skillDefinitionId: 3,
      valueSource: "PROFICIENCY_BONUS" as const,
      label: "Skilled",
    };
    expect(formStateToRequest(state)).toEqual({
      effectType: "MODIFICATION",
      targetType: "SKILL",
      skillDefinitionId: 3,
      type: "BONUS",
      valueSource: "PROFICIENCY_BONUS",
      label: "Skilled",
    });
  });

  it("omits both flatValue and sourceAbility for LEVEL", () => {
    const state = {
      ...defaultEffectFormState(),
      valueSource: "LEVEL" as const,
      label: "Sneak Attack Dice",
    };
    expect(formStateToRequest(state)).toEqual({
      effectType: "MODIFICATION",
      targetType: "ADJUSTABLE_VALUE",
      adjustableValue: "ARMOR_CLASS",
      type: "BONUS",
      valueSource: "LEVEL",
      label: "Sneak Attack Dice",
    });
  });

  it("builds a condition body", () => {
    const state = {
      ...defaultEffectFormState(),
      effectType: "CONDITION" as const,
      condition: "CHARMED" as const,
      mode: "IMMUNE" as const,
      label: "ignored",
    };
    expect(formStateToRequest(state)).toEqual({
      effectType: "CONDITION", condition: "CHARMED", mode: "IMMUNE",
    });
  });

  it("builds permanent and limited spell bodies", () => {
    const base = { ...defaultEffectFormState(), effectType: "SPELL" as const, spellId: 42 };
    expect(formStateToRequest({ ...base, accessType: "PERMANENT", maxUses: 3 })).toEqual({
      effectType: "SPELL", spellId: 42, accessType: "PERMANENT",
    });
    expect(
      formStateToRequest({
        ...base, accessType: "LIMITED", maxUses: 1, regainAt: "LONG_REST", useCost: 2,
      }),
    ).toEqual({
      effectType: "SPELL", spellId: 42, accessType: "LIMITED", maxUses: 1, regainAt: "LONG_REST",
      useCost: 2,
    });
  });

  it("omits maxUses, regainAt, and useCost for always-prepared and expanded-list access", () => {
    const base = {
      ...defaultEffectFormState(), effectType: "SPELL" as const, spellId: 42,
      maxUses: 5, regainAt: "SHORT_REST" as const, useCost: 3,
    };
    expect(formStateToRequest({ ...base, accessType: "ALWAYS_PREPARED" })).toEqual({
      effectType: "SPELL", spellId: 42, accessType: "ALWAYS_PREPARED",
    });
    expect(formStateToRequest({ ...base, accessType: "EXPANDED_LIST" })).toEqual({
      effectType: "SPELL", spellId: 42, accessType: "EXPANDED_LIST",
    });
  });
});

describe("validateEffectForm", () => {
  it("requires a label on modifications", () => {
    expect(validateEffectForm({ ...defaultEffectFormState(), label: " " })).toBe(
      "Label is required.",
    );
  });

  it("requires a skill when targeting SKILL", () => {
    expect(
      validateEffectForm({ ...defaultEffectFormState(), label: "x", targetType: "SKILL" }),
    ).toBe("Pick a skill.");
  });

  it("requires a spell on spell effects", () => {
    expect(
      validateEffectForm({ ...defaultEffectFormState(), effectType: "SPELL" }),
    ).toBe("Pick a spell.");
  });

  it("accepts a complete condition effect", () => {
    expect(
      validateEffectForm({ ...defaultEffectFormState(), effectType: "CONDITION" }),
    ).toBeNull();
  });

  it("requires useCost to be a positive integer for LIMITED access", () => {
    expect(
      validateEffectForm({
        ...defaultEffectFormState(), effectType: "SPELL", spellId: 42,
        accessType: "LIMITED", useCost: 0,
      }),
    ).toBe("useCost must be a positive integer");
  });

  it("accepts a complete limited spell with a valid useCost", () => {
    expect(
      validateEffectForm({
        ...defaultEffectFormState(), effectType: "SPELL", spellId: 42,
        accessType: "LIMITED", useCost: 2,
      }),
    ).toBeNull();
  });

  it("does not require useCost validity for non-LIMITED access", () => {
    expect(
      validateEffectForm({
        ...defaultEffectFormState(), effectType: "SPELL", spellId: 42,
        accessType: "PERMANENT", useCost: 0,
      }),
    ).toBeNull();
  });
});

describe("effectToFormState", () => {
  it("round-trips an existing modification back to the same request", () => {
    const effect = modification({
      type: "BONUS", valueSource: "ABILITY_MODIFIER", flatValue: null,
      sourceAbility: "CON", label: "Unarmored Defense (CON)",
    });
    expect(formStateToRequest(effectToFormState(effect))).toEqual({
      effectType: "MODIFICATION",
      targetType: "ADJUSTABLE_VALUE",
      adjustableValue: "ARMOR_CLASS",
      type: "BONUS",
      valueSource: "ABILITY_MODIFIER",
      sourceAbility: "CON",
      label: "Unarmored Defense (CON)",
    });
  });

  it("round-trips an existing limited spell", () => {
    const effect: SpellEffectDTO = {
      id: 1, effectType: "SPELL", spellId: 42, accessType: "LIMITED",
      maxUses: 2, regainAt: "SHORT_REST",
    };
    expect(formStateToRequest(effectToFormState(effect))).toEqual({
      effectType: "SPELL", spellId: 42, accessType: "LIMITED", maxUses: 2, regainAt: "SHORT_REST",
      useCost: 1,
    });
  });

  it("round-trips an existing limited spell's explicit useCost", () => {
    const effect: SpellEffectDTO = {
      id: 1, effectType: "SPELL", spellId: 42, accessType: "LIMITED",
      maxUses: 2, regainAt: "SHORT_REST", useCost: 3,
    };
    expect(formStateToRequest(effectToFormState(effect))).toEqual({
      effectType: "SPELL", spellId: 42, accessType: "LIMITED", maxUses: 2, regainAt: "SHORT_REST",
      useCost: 3,
    });
  });
});

describe("buildEffectLookups", () => {
  it("looks up skill and spell names by id", () => {
    const lookups = buildEffectLookups(
      [{ id: 3, name: "Acrobatics", mainAbility: "DEX" }],
      [{ id: 42, campaignId: null, name: "Fireball", level: 3 }],
    );
    expect(lookups.skillName(3)).toBe("Acrobatics");
    expect(lookups.spellName(42)).toBe("Fireball");
    expect(lookups.spellName(1)).toBeUndefined();
  });
});

describe("proficiency effects", () => {
  it("summarizes an armor grant flagged first class only", () => {
    expect(summarizeEffect(proficiency({ firstClassOnly: true }), lookups)).toBe(
      "Proficiency: Heavy Armor (first class only)",
    );
  });

  it("summarizes a skill expertise grant by skill name", () => {
    const effect = proficiency({
      category: "SKILL", value: null, skillDefinitionId: 7, level: "EXPERTISE",
    });
    const withPerception = { ...lookups, skillName: (id: number) => (id === 7 ? "Perception" : undefined) };
    expect(summarizeEffect(effect, withPerception)).toBe("Expertise: Perception");
  });

  it("summarizes a language grant", () => {
    expect(summarizeEffect(proficiency({ category: "LANGUAGE", value: "ELVISH" }), lookups)).toBe(
      "Proficiency: Elvish",
    );
  });

  it("requires a skill on a SKILL grant", () => {
    expect(
      validateEffectForm({ ...defaultEffectFormState(), effectType: "PROFICIENCY", category: "SKILL" }),
    ).toBe("Pick a skill.");
  });

  it("requires a value on a non-SKILL grant", () => {
    expect(
      validateEffectForm({ ...defaultEffectFormState(), effectType: "PROFICIENCY", category: "TOOL" }),
    ).toBe("Pick a proficiency.");
  });

  it("accepts a complete grant", () => {
    expect(
      validateEffectForm({
        ...defaultEffectFormState(), effectType: "PROFICIENCY", category: "ARMOR",
        proficiencyValue: "HEAVY_ARMOR",
      }),
    ).toBeNull();
  });

  it("defaults to an ARMOR grant with FULL level, not first class only", () => {
    const state = defaultEffectFormState();
    expect(state.category).toBe("ARMOR");
    expect(state.proficiencyValue).toBeNull();
    expect(state.proficiencyLevel).toBe("FULL");
    expect(state.firstClassOnly).toBe(false);
  });

  it("round-trips an ARMOR grant", () => {
    expect(formStateToRequest(effectToFormState(proficiency({ firstClassOnly: true })))).toEqual({
      effectType: "PROFICIENCY", category: "ARMOR", value: "HEAVY_ARMOR", firstClassOnly: true,
    });
  });

  it("round-trips a SKILL grant", () => {
    const effect = proficiency({
      category: "SKILL", value: null, skillDefinitionId: 3, level: "EXPERTISE",
    });
    expect(formStateToRequest(effectToFormState(effect))).toEqual({
      effectType: "PROFICIENCY", category: "SKILL", skillDefinitionId: 3, level: "EXPERTISE",
      firstClassOnly: false,
    });
  });

  it("builds proficiency labels from the labels response, prettifying without it", () => {
    const labels = {
      armorProficiencies: { HEAVY_ARMOR: "Heavy Armor" },
      weaponProficiencies: { CROSSBOW_LIGHT: "Crossbow, Light" },
      toolProficiencies: { THIEVES_TOOLS: "Thieves' Tools" },
      languages: { ELVISH: "Elvish" },
    };
    const withLabels = buildEffectLookups([], [], labels);
    expect(withLabels.proficiencyLabel("ARMOR", "HEAVY_ARMOR")).toBe("Heavy Armor");
    expect(withLabels.proficiencyLabel("WEAPON", "CROSSBOW_LIGHT")).toBe("Crossbow, Light");
    expect(withLabels.proficiencyLabel("TOOL", "THIEVES_TOOLS")).toBe("Thieves' Tools");
    expect(withLabels.proficiencyLabel("LANGUAGE", "ELVISH")).toBe("Elvish");
    expect(buildEffectLookups([], []).proficiencyLabel("WEAPON", "CROSSBOW_LIGHT")).toBe("Crossbow Light");
  });
});
