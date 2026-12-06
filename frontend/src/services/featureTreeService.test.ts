import { describe, it, expect, vi, beforeEach } from "vitest";
import { api } from "@/services/authService";
import {
  rootPath,
  stripIrrelevantEffectFields,
  treeCreateAction,
  treeCreateOption,
  treeCreateSelection,
  treeUpdateAction,
  treeUpdateEffect,
} from "./featureTreeService";

vi.mock("@/services/authService", () => ({
  api: {
    get: vi.fn(),
    post: vi.fn(),
    put: vi.fn(),
    delete: vi.fn(),
  },
}));

const mockedApi = vi.mocked(api, true);

beforeEach(() => {
  vi.clearAllMocks();
});

describe("featureTreeService", () => {
  it("rootPath builds a class or subclass root path", () => {
    expect(rootPath(7, { kind: "class", id: 3 })).toBe("/7/classes/3");
    expect(rootPath(7, { kind: "subclass", id: 4 })).toBe("/7/subclasses/4");
    expect(rootPath(7, { kind: "species", id: 9 })).toBe("/7/species/9");
    expect(rootPath(7, { kind: "feat", id: 3 })).toBe("/7/feats/3");
  });

  it("treeCreateAction posts to the root's features/actions URL, stripping attack-only fields from a non-attack body", async () => {
    mockedApi.post.mockResolvedValue({ data: {} });
    const dto = {
      actionType: "BONUS_ACTION" as const,
      isAttack: false,
      description: "Rage",
      range: 5,
    };
    await treeCreateAction(7, 5, { kind: "subclass", id: 4 }, 10, dto);
    expect(mockedApi.post).toHaveBeenCalledWith(
      "/7/subclasses/4/features/10/actions",
      { actionType: "BONUS_ACTION", isAttack: false, description: "Rage" },
      { params: { userId: 5 } },
    );
  });

  it("treeUpdateEffect puts to the root's typed effect URL, stripping irrelevant effect fields", async () => {
    mockedApi.put.mockResolvedValue({ data: {} });
    const dto = {
      effectType: "SPELL" as const,
      spellId: 42,
      accessType: "PERMANENT" as const,
      maxUses: 1,
      regainAt: "LONG_REST" as const,
    };
    await treeUpdateEffect(7, 5, { kind: "subclass", id: 4 }, 10, 20, "CONDITION", 30, dto);
    expect(mockedApi.put).toHaveBeenCalledWith(
      "/7/subclasses/4/features/10/passives/20/effects/CONDITION/30",
      { effectType: "SPELL", spellId: 42, accessType: "PERMANENT" },
      { params: { userId: 5 } },
    );
  });

  it("treeCreateAction keeps useCost for a non-attack body (it's not attack-only)", async () => {
    mockedApi.post.mockResolvedValue({ data: {} });
    const dto = {
      actionType: "BONUS_ACTION" as const,
      isAttack: false,
      description: "Second Wind",
      useCost: 1,
    };
    await treeCreateAction(7, 5, { kind: "subclass", id: 4 }, 10, dto);
    expect(mockedApi.post).toHaveBeenCalledWith(
      "/7/subclasses/4/features/10/actions",
      { actionType: "BONUS_ACTION", isAttack: false, description: "Second Wind", useCost: 1 },
      { params: { userId: 5 } },
    );
  });

  it("treeUpdateAction keeps useCost and the full explicit damage shape for an attack body", async () => {
    mockedApi.put.mockResolvedValue({ data: {} });
    const dto = {
      actionType: "ACTION" as const,
      isAttack: true,
      description: "Fire Bolt",
      mainAbility: "INT" as const,
      range: 120,
      durationAmount: 1,
      durationUnit: "ROUNDS" as const,
      useCost: 2,
      damages: [
        {
          die: "D10" as const,
          amount: 1,
          baseDamage: null,
          damageType: "FIRE" as const,
          valueSource: "ABILITY_MODIFIER" as const,
          abilityRef: "INT" as const,
          castQuantity: 1,
          scalingRows: [{ classLevel: 5, amount: 2, die: null, flatDamage: null }],
        },
      ],
    };
    await treeUpdateAction(7, 5, { kind: "subclass", id: 4 }, 10, 20, dto);
    expect(mockedApi.put).toHaveBeenCalledWith(
      "/7/subclasses/4/features/10/actions/20",
      dto,
      { params: { userId: 5 } },
    );
  });

  it("treeCreateOption posts to the root choice's options URL", async () => {
    mockedApi.post.mockResolvedValue({ data: {} });
    const dto = { name: "Archery", description: "+2", maxUses: 1, regainAt: "SHORT_REST" as const };
    await treeCreateOption(7, 5, { kind: "subclass", id: 4 }, 20, dto);
    expect(mockedApi.post).toHaveBeenCalledWith(
      "/7/subclasses/4/features/20/options",
      dto,
      { params: { userId: 5 } },
    );
  });

  it("treeCreateSelection posts a nested Selection under an option (feats D6)", async () => {
    mockedApi.post.mockResolvedValue({ data: {} });
    const dto = {
      kind: "CHOICE" as const,
      name: "Cantrips",
      level: 1,
      description: "Two cantrips.",
      pickCounts: [{ level: 1, picks: 2 }],
      selectionType: "SPELLS" as const,
      spellLevel: 0,
      spellClassId: 4,
    };
    await treeCreateSelection(7, 5, { kind: "feat", id: 3 }, 21, dto);
    expect(mockedApi.post).toHaveBeenCalledWith("/7/feats/3/features/21/selections", dto, {
      params: { userId: 5 },
    });
  });

  it("stripIrrelevantEffectFields preserves ALWAYS_PREPARED accessType for non-LIMITED spell effects", () => {
    const dto = {
      effectType: "SPELL" as const,
      spellId: 42,
      accessType: "ALWAYS_PREPARED" as const,
      maxUses: 1,
      regainAt: "LONG_REST" as const,
      useCost: 5,
    };
    const result = stripIrrelevantEffectFields(dto);
    expect(result).toEqual({ effectType: "SPELL", spellId: 42, accessType: "ALWAYS_PREPARED" });
  });

  it("stripIrrelevantEffectFields includes maxUses and regainAt for LIMITED spell effects", () => {
    const dto = {
      effectType: "SPELL" as const,
      spellId: 42,
      accessType: "LIMITED" as const,
      maxUses: 3,
      regainAt: "SHORT_REST" as const,
    };
    const result = stripIrrelevantEffectFields(dto);
    expect(result).toEqual({
      effectType: "SPELL",
      spellId: 42,
      accessType: "LIMITED",
      maxUses: 3,
      regainAt: "SHORT_REST",
    });
  });

  it("stripIrrelevantEffectFields includes useCost for LIMITED spell effects", () => {
    const dto = {
      effectType: "SPELL" as const,
      spellId: 42,
      accessType: "LIMITED" as const,
      maxUses: 3,
      regainAt: "SHORT_REST" as const,
      useCost: 2,
    };
    const result = stripIrrelevantEffectFields(dto);
    expect(result).toEqual({
      effectType: "SPELL",
      spellId: 42,
      accessType: "LIMITED",
      maxUses: 3,
      regainAt: "SHORT_REST",
      useCost: 2,
    });
  });

  it("stripIrrelevantEffectFields keeps skillDefinitionId/level and drops value on a SKILL grant", () => {
    const result = stripIrrelevantEffectFields({
      effectType: "PROFICIENCY", category: "SKILL", value: "HEAVY_ARMOR",
      skillDefinitionId: 3, level: "EXPERTISE",
    });
    expect(result).toEqual({
      effectType: "PROFICIENCY", category: "SKILL", skillDefinitionId: 3, level: "EXPERTISE",
    });
  });

  it("stripIrrelevantEffectFields defaults a SKILL grant's level to FULL", () => {
    const result = stripIrrelevantEffectFields({
      effectType: "PROFICIENCY", category: "SKILL", skillDefinitionId: 3,
    });
    expect(result).toEqual({
      effectType: "PROFICIENCY", category: "SKILL", skillDefinitionId: 3, level: "FULL",
    });
  });

  it("stripIrrelevantEffectFields drops skillDefinitionId/level on an ARMOR grant", () => {
    const result = stripIrrelevantEffectFields({
      effectType: "PROFICIENCY", category: "ARMOR", value: "HEAVY_ARMOR",
      skillDefinitionId: 3, level: "EXPERTISE",
    });
    expect(result).toEqual({ effectType: "PROFICIENCY", category: "ARMOR", value: "HEAVY_ARMOR" });
  });

  // The backend treats a missing firstClassOnly as "unchanged" on edit, so an
  // explicit false must survive or unticking the box could never clear it.
  it("stripIrrelevantEffectFields sends firstClassOnly only when the caller set it", () => {
    expect(
      stripIrrelevantEffectFields({
        effectType: "PROFICIENCY", category: "ARMOR", value: "HEAVY_ARMOR", firstClassOnly: true,
      }),
    ).toEqual({ effectType: "PROFICIENCY", category: "ARMOR", value: "HEAVY_ARMOR", firstClassOnly: true });
    expect(
      stripIrrelevantEffectFields({
        effectType: "PROFICIENCY", category: "SKILL", skillDefinitionId: 3, level: "FULL",
        firstClassOnly: false,
      }),
    ).toEqual({
      effectType: "PROFICIENCY", category: "SKILL", skillDefinitionId: 3, level: "FULL",
      firstClassOnly: false,
    });
    expect(
      stripIrrelevantEffectFields({ effectType: "PROFICIENCY", category: "LANGUAGE", value: "ELVISH" }),
    ).not.toHaveProperty("firstClassOnly");
  });
});

describe("featureTreeService, backgrounds", () => {
  it("rootPath builds a background root path", () => {
    expect(rootPath(7, { kind: "background", id: 3 })).toBe("/7/backgrounds/3");
  });
});
