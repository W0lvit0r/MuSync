import { describe, it, expect, vi, beforeEach } from "vitest";
import { api } from "@/services/authService";
import {
  getClasses,
  getClass,
  createClass,
  renameClass,
  deleteClass,
  createFeature,
  updateFeature,
  deleteFeature,
  createAction,
  updateAction,
  deleteAction,
  createPassive,
  updatePassive,
  deletePassive,
  createEffect,
  updateEffect,
  deleteEffect,
  getErrorMessage,
  stripAttackOnlyFields,
} from "./classesService";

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

describe("classesService", () => {
  it("getClasses fetches the campaign's class list", async () => {
    mockedApi.get.mockResolvedValue({ data: [] });
    const result = await getClasses(7, 5);
    expect(mockedApi.get).toHaveBeenCalledWith("/7/classes", {
      params: { userId: 5 },
    });
    expect(result).toEqual([]);
  });

  it("getClass fetches one class", async () => {
    const cls = { id: 1 };
    mockedApi.get.mockResolvedValue({ data: cls });
    const result = await getClass(7, 5, 1);
    expect(mockedApi.get).toHaveBeenCalledWith("/7/classes/1", {
      params: { userId: 5 },
    });
    expect(result).toBe(cls);
  });

  it("createClass posts the name", async () => {
    const cls = { id: 1, name: "Barbarian" };
    mockedApi.post.mockResolvedValue({ data: cls });
    const result = await createClass(7, 5, { name: "Barbarian" });
    expect(mockedApi.post).toHaveBeenCalledWith(
      "/7/classes",
      { name: "Barbarian" },
      { params: { userId: 5 } },
    );
    expect(result).toBe(cls);
  });

  it("renameClass puts the new name to the class's URL", async () => {
    mockedApi.put.mockResolvedValue({ data: {} });
    await renameClass(7, 5, 1, { name: "Berserker" });
    expect(mockedApi.put).toHaveBeenCalledWith(
      "/7/classes/1",
      { name: "Berserker" },
      { params: { userId: 5 } },
    );
  });

  it("renameClass forwards casterProgression when the caller sets it", async () => {
    mockedApi.put.mockResolvedValue({ data: {} });
    await renameClass(7, 5, 1, { name: "Berserker", casterProgression: "HALF" });
    expect(mockedApi.put).toHaveBeenCalledWith(
      "/7/classes/1",
      { name: "Berserker", casterProgression: "HALF" },
      { params: { userId: 5 } },
    );
  });

  it("deleteClass deletes the class's URL", async () => {
    mockedApi.delete.mockResolvedValue({ data: undefined });
    await deleteClass(7, 5, 1);
    expect(mockedApi.delete).toHaveBeenCalledWith("/7/classes/1", {
      params: { userId: 5 },
    });
  });

  it("createFeature posts to the class's features URL", async () => {
    const cls = { id: 1 };
    mockedApi.post.mockResolvedValue({ data: cls });
    const dto = { level: 1, description: "Rage", maxUses: 2, regainAt: "LONG_REST" as const };
    const result = await createFeature(7, 5, 1, dto);
    expect(mockedApi.post).toHaveBeenCalledWith(
      "/7/classes/1/features",
      dto,
      { params: { userId: 5 } },
    );
    expect(result).toBe(cls);
  });

  it("updateFeature puts to the feature's URL", async () => {
    mockedApi.put.mockResolvedValue({ data: {} });
    const dto = { level: 1, description: "Rage" };
    await updateFeature(7, 5, 1, 10, dto);
    expect(mockedApi.put).toHaveBeenCalledWith(
      "/7/classes/1/features/10",
      dto,
      { params: { userId: 5 } },
    );
  });

  it("deleteFeature deletes the feature's URL", async () => {
    const cls = { id: 1 };
    mockedApi.delete.mockResolvedValue({ data: cls });
    const result = await deleteFeature(7, 5, 1, 10);
    expect(mockedApi.delete).toHaveBeenCalledWith("/7/classes/1/features/10", {
      params: { userId: 5 },
    });
    expect(result).toBe(cls);
  });

  it("createAction posts a non-attack body without attack-only fields", async () => {
    const cls = { id: 1 };
    mockedApi.post.mockResolvedValue({ data: cls });
    const dto = { actionType: "BONUS_ACTION" as const, isAttack: false, description: "Rage" };
    await createAction(7, 5, 1, 10, dto);
    expect(mockedApi.post).toHaveBeenCalledWith(
      "/7/classes/1/features/10/actions",
      { actionType: "BONUS_ACTION", isAttack: false, description: "Rage" },
      { params: { userId: 5 } },
    );
  });

  it("createAction strips attack-only fields from a non-attack body even if the caller mistakenly set them", async () => {
    const cls = { id: 1 };
    mockedApi.post.mockResolvedValue({ data: cls });
    const dto = {
      actionType: "BONUS_ACTION" as const,
      isAttack: false,
      description: "Rage",
      mainAbility: "STR" as const,
      range: 5,
      durationAmount: 1,
      durationUnit: "ROUNDS" as const,
      damages: [{ die: "D6" as const, amount: 1, baseDamage: null, damageType: "SLASHING" as const }],
    };
    await createAction(7, 5, 1, 10, dto);
    expect(mockedApi.post).toHaveBeenCalledWith(
      "/7/classes/1/features/10/actions",
      { actionType: "BONUS_ACTION", isAttack: false, description: "Rage" },
      { params: { userId: 5 } },
    );
  });

  it("createAction posts an attack body with all attack-only fields and damages", async () => {
    const cls = { id: 1 };
    mockedApi.post.mockResolvedValue({ data: cls });
    const dto = {
      actionType: "ACTION" as const,
      isAttack: true,
      description: "Greataxe Swing",
      parentActionId: null,
      mainAbility: "STR" as const,
      range: 5,
      durationAmount: 1,
      durationUnit: "ROUNDS" as const,
      damages: [{ die: "D12" as const, amount: 1, baseDamage: null, damageType: "SLASHING" as const }],
    };
    await createAction(7, 5, 1, 10, dto);
    expect(mockedApi.post).toHaveBeenCalledWith(
      "/7/classes/1/features/10/actions",
      dto,
      { params: { userId: 5 } },
    );
  });

  it("updateAction puts to the action's URL", async () => {
    mockedApi.put.mockResolvedValue({ data: {} });
    const dto = { actionType: "ACTION" as const, isAttack: false, description: "Renamed" };
    await updateAction(7, 5, 1, 10, 100, dto);
    expect(mockedApi.put).toHaveBeenCalledWith(
      "/7/classes/1/features/10/actions/100",
      dto,
      { params: { userId: 5 } },
    );
  });

  it("updateAction strips attack-only fields from a non-attack body even if the caller mistakenly set them", async () => {
    mockedApi.put.mockResolvedValue({ data: {} });
    const dto = {
      actionType: "ACTION" as const,
      isAttack: false,
      description: "Renamed",
      mainAbility: "STR" as const,
      range: 5,
      durationAmount: 1,
      durationUnit: "ROUNDS" as const,
      damages: [{ die: "D6" as const, amount: 1, baseDamage: null, damageType: "SLASHING" as const }],
    };
    await updateAction(7, 5, 1, 10, 100, dto);
    expect(mockedApi.put).toHaveBeenCalledWith(
      "/7/classes/1/features/10/actions/100",
      { actionType: "ACTION", isAttack: false, description: "Renamed" },
      { params: { userId: 5 } },
    );
  });

  it("deleteAction deletes the action's URL", async () => {
    const cls = { id: 1 };
    mockedApi.delete.mockResolvedValue({ data: cls });
    const result = await deleteAction(7, 5, 1, 10, 100);
    expect(mockedApi.delete).toHaveBeenCalledWith(
      "/7/classes/1/features/10/actions/100",
      { params: { userId: 5 } },
    );
    expect(result).toBe(cls);
  });


  it("createPassive posts name and description to the feature's passives URL", async () => {
    const cls = { id: 1 };
    mockedApi.post.mockResolvedValue({ data: cls });
    const dto = { name: "Unarmored Defense", description: "AC = 10 + DEX + CON" };
    const result = await createPassive(7, 5, 1, 10, dto);
    expect(mockedApi.post).toHaveBeenCalledWith(
      "/7/classes/1/features/10/passives",
      dto,
      { params: { userId: 5 } },
    );
    expect(result).toBe(cls);
  });

  it("updatePassive puts to the passive's URL", async () => {
    mockedApi.put.mockResolvedValue({ data: {} });
    const dto = { name: "Renamed", description: "d" };
    await updatePassive(7, 5, 1, 10, 50, dto);
    expect(mockedApi.put).toHaveBeenCalledWith(
      "/7/classes/1/features/10/passives/50",
      dto,
      { params: { userId: 5 } },
    );
  });

  it("deletePassive deletes the passive's URL", async () => {
    const cls = { id: 1 };
    mockedApi.delete.mockResolvedValue({ data: cls });
    const result = await deletePassive(7, 5, 1, 10, 50);
    expect(mockedApi.delete).toHaveBeenCalledWith(
      "/7/classes/1/features/10/passives/50",
      { params: { userId: 5 } },
    );
    expect(result).toBe(cls);
  });

  it("createEffect posts to the passive's effects URL", async () => {
    mockedApi.post.mockResolvedValue({ data: {} });
    const dto = { effectType: "CONDITION" as const, condition: "POISONED" as const, mode: "IMMUNE" as const };
    await createEffect(7, 5, 1, 10, 50, dto);
    expect(mockedApi.post).toHaveBeenCalledWith(
      "/7/classes/1/features/10/passives/50/effects",
      dto,
      { params: { userId: 5 } },
    );
  });

  it("createEffect strips modification fields that don't match the target type and value source", async () => {
    mockedApi.post.mockResolvedValue({ data: {} });
    const dto = {
      effectType: "MODIFICATION" as const,
      targetType: "SPEED" as const,
      adjustableValue: "ARMOR_CLASS" as const,
      skillDefinitionId: 3,
      savingThrowAbility: "STR" as const,
      speedType: "WALKING" as const,
      senseType: "DARKVISION" as const,
      type: "BONUS" as const,
      valueSource: "FLAT" as const,
      flatValue: 10,
      sourceAbility: "DEX" as const,
      label: "Fast Movement",
    };
    await createEffect(7, 5, 1, 10, 50, dto);
    expect(mockedApi.post).toHaveBeenCalledWith(
      "/7/classes/1/features/10/passives/50/effects",
      {
        effectType: "MODIFICATION",
        targetType: "SPEED",
        speedType: "WALKING",
        type: "BONUS",
        valueSource: "FLAT",
        flatValue: 10,
        label: "Fast Movement",
      },
      { params: { userId: 5 } },
    );
  });

  it("updateEffect puts to the typed effect URL and strips limited-only spell fields from a permanent spell", async () => {
    mockedApi.put.mockResolvedValue({ data: {} });
    const dto = {
      effectType: "SPELL" as const,
      spellId: 42,
      accessType: "PERMANENT" as const,
      maxUses: 1,
      regainAt: "LONG_REST" as const,
    };
    await updateEffect(7, 5, 1, 10, 50, "SPELL", 300, dto);
    expect(mockedApi.put).toHaveBeenCalledWith(
      "/7/classes/1/features/10/passives/50/effects/SPELL/300",
      { effectType: "SPELL", spellId: 42, accessType: "PERMANENT" },
      { params: { userId: 5 } },
    );
  });

  it("deleteEffect deletes the typed effect URL", async () => {
    const cls = { id: 1 };
    mockedApi.delete.mockResolvedValue({ data: cls });
    const result = await deleteEffect(7, 5, 1, 10, 50, "MODIFICATION", 200);
    expect(mockedApi.delete).toHaveBeenCalledWith(
      "/7/classes/1/features/10/passives/50/effects/MODIFICATION/200",
      { params: { userId: 5 } },
    );
    expect(result).toBe(cls);
  });
  it("getErrorMessage extracts the BE message from a 400/409 response", () => {
    const err = {
      isAxiosError: true,
      response: { data: { message: "A class with that name already exists." } },
    };
    expect(getErrorMessage(err, "fallback")).toBe(
      "A class with that name already exists.",
    );
  });

  it("getErrorMessage falls back for a non-axios error", () => {
    expect(getErrorMessage(new Error("boom"), "fallback")).toBe("fallback");
  });

  it("stripAttackOnlyFields also drops attackModifier from non-attacks", () => {
    expect(
      stripAttackOnlyFields({
        actionType: "ACTION", isAttack: false, description: "Rage", attackModifier: 1,
      }),
    ).toEqual({ actionType: "ACTION", isAttack: false, description: "Rage" });
  });
});
